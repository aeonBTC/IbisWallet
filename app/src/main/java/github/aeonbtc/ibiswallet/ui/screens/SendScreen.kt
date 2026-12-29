
package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.aeonbtc.ibiswallet.data.model.SendProgressStatus
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.DryRunResult
import github.aeonbtc.ibiswallet.data.model.FeeEstimationResult
import github.aeonbtc.ibiswallet.data.model.Recipient
import github.aeonbtc.ibiswallet.data.model.ReviewInput
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.data.model.WalletState
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinUiState
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinUriParser
import github.aeonbtc.ibiswallet.nfc.NfcReaderUiState
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.AvailableBalanceMaxRow
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.NfcStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.PayjoinSenderSessionCard
import github.aeonbtc.ibiswallet.ui.components.QrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.RecipientAddressPreview
import github.aeonbtc.ibiswallet.ui.components.RecipientRailBadge
import github.aeonbtc.ibiswallet.ui.components.ReviewTransactionHeader
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.ScrollableDialogSurface
import github.aeonbtc.ibiswallet.ui.components.SendExternalOriginBanner
import github.aeonbtc.ibiswallet.ui.components.SignTransactionRow
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.components.StatusBadge
import github.aeonbtc.ibiswallet.ui.components.TransactionExportDialog
import github.aeonbtc.ibiswallet.ui.components.TransactionExportFormat
import github.aeonbtc.ibiswallet.ui.components.formatFeeRate
import github.aeonbtc.ibiswallet.ui.components.send.SendProgressSection
import github.aeonbtc.ibiswallet.ui.components.send.ReviewInputLine
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewInputs
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewInputsHeader
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewInputsList
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewValueColumn
import github.aeonbtc.ibiswallet.ui.components.send.SendStep
import github.aeonbtc.ibiswallet.ui.components.send.SendStepState
import github.aeonbtc.ibiswallet.ui.components.send.SendReceiptLine
import github.aeonbtc.ibiswallet.ui.components.send.SendSuccessInfo
import github.aeonbtc.ibiswallet.ui.components.send.SendSuccessSection
import github.aeonbtc.ibiswallet.ui.components.send.SendPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.send.SendSummary
import github.aeonbtc.ibiswallet.ui.components.send.abbreviateReviewAddress
import github.aeonbtc.ibiswallet.ui.components.send.reviewUsdSubtext
import github.aeonbtc.ibiswallet.ui.theme.AccentRed
import github.aeonbtc.ibiswallet.ui.theme.AccentTeal
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.WarningYellow
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.BitcoinUtils
import github.aeonbtc.ibiswallet.util.SilentPayment
import github.aeonbtc.ibiswallet.util.canOpenBitcoinSendReview
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import github.aeonbtc.ibiswallet.viewmodel.SendScreenDraft
import github.aeonbtc.ibiswallet.viewmodel.SendSigningState
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel
import github.aeonbtc.ibiswallet.viewmodel.WalletUiState
import kotlin.time.Duration.Companion.milliseconds
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun SendScreen(
    walletState: WalletState = WalletState(),
    uiState: WalletUiState = WalletUiState(),
    denomination: String = SecureStorage.DENOMINATION_BTC,
    utxos: List<UtxoInfo> = emptyList(),
    feeEstimationState: FeeEstimationResult = FeeEstimationResult.Disabled,
    minFeeRate: Double = 1.0,
    preSelectedUtxo: UtxoInfo? = null,
    spendUnconfirmed: Boolean = true,
    requireCoinControl: Boolean = false,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    isWatchOnly: Boolean = false,
    draft: SendScreenDraft = SendScreenDraft(),
    onRefreshFees: () -> Unit = {},
    onClearPreSelectedUtxo: () -> Unit = {},
    onUpdateDraft: (SendScreenDraft) -> Unit = {},
    onCheckSelfTransferAddress: (String) -> Unit = {},
    dryRunResult: DryRunResult? = null,
    isDryRunInProgress: Boolean = false,
    isRecipientSelfTransfer: Boolean = false,
    onEstimateFee: (
        address: String,
        amountSats: ULong,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        isMaxSend: Boolean,
        excludeSilentPaymentUtxos: Boolean,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onEstimateFeeMulti: (
        recipients: List<Recipient>,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
    ) -> Unit = { _, _, _ -> },
    onClearDryRun: () -> Unit = {},
    sendSigningState: SendSigningState = SendSigningState(),
    onSignSend: (
        address: String,
        amountSats: ULong,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        precomputedFeeSats: Long?,
        excludeSilentPaymentUtxos: Boolean,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onSignSendMulti: (
        recipients: List<Recipient>,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        precomputedFeeSats: Long?,
    ) -> Unit = { _, _, _, _ -> },
    onBroadcastSignedSend: (label: String?) -> Unit = {},
    onClearSignedSend: () -> Unit = {},
    onExportUnsigned: suspend (
        address: String,
        amountSats: ULong,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        excludeSilentPaymentUtxos: Boolean,
    ) -> String? = { _, _, _, _, _ -> null },
    onExportUnsignedMulti: suspend (
        recipients: List<Recipient>,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
    ) -> String? = { _, _, _ -> null },
    onCreatePsbt: (
        address: String,
        amountSats: ULong,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
        isMaxSend: Boolean,
        precomputedFeeSats: Long?,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onCreatePsbtMulti: (
        recipients: List<Recipient>,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
        precomputedFeeSats: Long?,
    ) -> Unit = { _, _, _, _, _ -> },
    onNavigateToSign: () -> Unit = {},
    onSendComplete: () -> Unit = {},
    onHandleScannedInput: (String) -> Boolean = { false },
    onHandleRecipientInput: (String) -> Boolean = { false },
    externalOriginOrigin: WalletViewModel.PendingSendOrigin? = null,
    onClearExternalOriginNotice: () -> Unit = {},
    payjoinEnabled: Boolean = false,
    payjoinState: PayjoinUiState = PayjoinUiState(),
    onStartPayjoinSend: (
        rawBip21Uri: String,
        feeRate: Double,
        label: String?,
        payjoinRequired: Boolean,
        onStarted: () -> Unit,
    ) -> Unit = { _, _, _, _, _ -> },
    onApprovePayjoinProposal: (String) -> Unit = {},
    onBroadcastPayjoinFallback: (String) -> Unit = {},
    onCancelPayjoinSession: (String) -> Unit = {},
    onDismissPayjoinSession: () -> Unit = {},
) {
    // Initialize state from draft
    var recipientAddress by remember { mutableStateOf(draft.recipientAddress) }
    var amountInput by remember { mutableStateOf(draft.amountInput) }
    var feeRate by remember { mutableDoubleStateOf(draft.feeRate) }
    var payjoinUri by remember { mutableStateOf(draft.payjoinUri) }
    var payjoinRequired by remember { mutableStateOf(draft.payjoinRequired) }
    var usePayjoin by remember { mutableStateOf(true) }

    // USD input mode state (only available when btcPrice is available)
    var isUsdMode by remember { mutableStateOf(false) }

    // QR scanner state
    var showQrScanner by remember { mutableStateOf(false) }

    // Coin control state
    var showCoinControl by remember { mutableStateOf(false) }
    val selectedUtxos = remember { mutableStateListOf<UtxoInfo>() }

    // Handle pre-selected UTXO from AllUtxosScreen
    LaunchedEffect(preSelectedUtxo) {
        if (preSelectedUtxo != null) {
            selectedUtxos.clear()
            selectedUtxos.add(preSelectedUtxo)
            onClearPreSelectedUtxo()
        }
    }

    // NFC reader mode - enable reading NFC tags while on the Send screen.
    // When another device broadcasts a bitcoin - URI via NFC (e.g. from another
    // wallet's Receive screen), tapping fills the address and amount fields.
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

    // Multi-recipient mode
    var isMultiMode by remember { mutableStateOf(false) }
    var showMultiDialog by remember { mutableStateOf(false) }
    // Each entry is (address, amountInput) pair - mutable state list for dynamic rows
    val multiRecipients = remember { mutableStateListOf<Pair<String, String>>() }

    // Max mode state (disabled in multi-recipient mode)
    var isMaxMode by remember { mutableStateOf(draft.isMaxSend) }

    // Label state
    var showLabelField by remember { mutableStateOf(draft.label.isNotEmpty()) }
    var labelText by remember { mutableStateOf(draft.label) }

    fun clearLocalSendForm() {
        recipientAddress = ""
        amountInput = ""
        feeRate = SendScreenDraft().feeRate
        payjoinUri = null
        payjoinRequired = false
        usePayjoin = true
        isUsdMode = false
        showQrScanner = false
        showCoinControl = false
        selectedUtxos.clear()
        isMultiMode = false
        showMultiDialog = false
        multiRecipients.clear()
        isMaxMode = false
        showLabelField = false
        labelText = ""
        onClearDryRun()
    }

    // Filter out frozen and Payjoin-reserved UTXOs; Silent Payment UTXOs are
    // additionally excluded from Coin Control and available balance whenever
    // Payjoin is active on this send.
    val allSelectableUtxos = remember(utxos) { utxos.filter { !it.isFrozen && !it.isPayjoinReserved } }

    // Restore selected UTXOs from draft
    LaunchedEffect(draft.selectedUtxoOutpoints, allSelectableUtxos) {
        if (draft.selectedUtxoOutpoints.isNotEmpty() && selectedUtxos.isEmpty()) {
            val restoredUtxos = selectCoinControlUtxos(draft.selectedUtxoOutpoints, allSelectableUtxos)
            selectedUtxos.addAll(restoredUtxos)
        }
    }

    LaunchedEffect(allSelectableUtxos) {
        reconcileCoinControlSelection(selectedUtxos, allSelectableUtxos)
    }

    var showConfirmDialog by remember { mutableStateOf(false) }

    // Sync local state when draft changes (QR scan from balance screen, or reset after send)
    LaunchedEffect(draft) {
        if (showConfirmDialog) return@LaunchedEffect
        if (draft.recipientAddress.isEmpty() && draft.amountInput.isEmpty() &&
            recipientAddress.isNotEmpty()
        ) {
            // Draft was cleared, reset local state
            recipientAddress = ""
            amountInput = ""
            feeRate = 1.0
            payjoinUri = null
            payjoinRequired = false
            usePayjoin = true
            isUsdMode = false
            isMaxMode = false
            showLabelField = false
            labelText = ""
            selectedUtxos.clear()
        } else if (draft.recipientAddress.isNotEmpty() &&
            (draft.recipientAddress != recipientAddress || draft.payjoinUri != payjoinUri)
        ) {
            // Draft was populated (e.g. QR scan from balance screen), apply to local state
            recipientAddress = draft.recipientAddress
            payjoinUri = draft.payjoinUri
            payjoinRequired = draft.payjoinRequired
            usePayjoin = true
            if (draft.amountInput.isNotEmpty()) {
                amountInput = draft.amountInput
            }
            if (draft.label.isNotEmpty()) {
                labelText = draft.label
                showLabelField = true
            }
            if (draft.feeRate != feeRate) {
                feeRate = draft.feeRate
            }
            isMaxMode = draft.isMaxSend
            // Consume the draft so it doesn't re-apply on future navigations
            onUpdateDraft(SendScreenDraft())
        }
    }

    // Address validation
    val addressValidationError = remember(recipientAddress) { validateBitcoinAddress(recipientAddress) }
    val isAddressValid = recipientAddress.isNotBlank() && addressValidationError == null
    val isSilentPaymentRecipient = remember(recipientAddress) { SilentPayment.isSilentPaymentAddress(recipientAddress) }
    val isSelfTransfer = isAddressValid && !isSilentPaymentRecipient && isRecipientSelfTransfer
    val selectedUtxoSnapshot = selectedUtxos.toList()
    val hasSelectedSilentPaymentUtxo = remember(selectedUtxoSnapshot) { selectedUtxoSnapshot.any { it.isSilentPayment } }
    val canUsePayjoin =
        payjoinEnabled &&
            !isWatchOnly &&
            !isMultiMode &&
            !isSelfTransfer &&
            !isSilentPaymentRecipient &&
            !hasSelectedSilentPaymentUtxo &&
            !payjoinUri.isNullOrBlank()
    val isPayjoinSendActive = canUsePayjoin && (usePayjoin || payjoinRequired)
    val spendableUtxos =
        remember(allSelectableUtxos, isPayjoinSendActive) {
            if (isPayjoinSendActive) {
                allSelectableUtxos.filter { !it.isSilentPayment }
            } else {
                allSelectableUtxos
            }
        }

    LaunchedEffect(recipientAddress, isAddressValid, walletState.activeWallet?.id) {
        if (isAddressValid && !isSilentPaymentRecipient) {
            onCheckSelfTransferAddress(recipientAddress)
        } else {
            onCheckSelfTransferAddress("")
        }
    }

    // Seeded from the global denomination; amount-mode cycling stays local to this screen.
    var useSats by remember { mutableStateOf(denomination == SecureStorage.DENOMINATION_SATS) }

    // Save draft whenever relevant state changes
    LaunchedEffect(recipientAddress, amountInput, labelText, feeRate, isMaxMode, selectedUtxos.toList(), payjoinUri, payjoinRequired) {
        onUpdateDraft(
            SendScreenDraft(
                recipientAddress = recipientAddress,
                amountInput = amountInput,
                label = labelText,
                feeRate = feeRate,
                isMaxSend = isMaxMode,
                selectedUtxoOutpoints = selectedUtxos.map { it.outpoint },
                payjoinUri = payjoinUri,
                payjoinRequired = payjoinRequired,
            ),
        )
    }

    // Convert input to sats based on denomination or USD mode.
    // Overflow/finite-guarded - dust like 0.000000001 BTC (0.1 sats) must not pass
    // a `> 0` Double check then round to 0 sats; huge inputs must not saturate
    // to Long.MAX. Callers use the rounded Long (null = invalid).
    fun Double.toSafeSatsLong(): Long? {
        if (!this.isFinite() || this <= 0.0 || this > Long.MAX_VALUE.toDouble()) return null
        return this.roundToLong().takeIf { it > 0 }
    }
    val amountSats =
        remember(amountInput, isUsdMode, btcPrice, useSats) {
            try {
                when {
                    isUsdMode && btcPrice != null && btcPrice > 0 -> {
                        // Input is in USD, convert to sats - USD / price * 100_000_000
                        val usdAmount = amountInput.toDoubleOrNull() ?: return@remember 0.0
                        if (!usdAmount.isFinite() || usdAmount <= 0.0) return@remember 0.0
                        val sats = (usdAmount / btcPrice) * 100_000_000
                        sats.toSafeSatsLong()?.toDouble() ?: 0.0
                    }
                    useSats -> {
                        // Input is already in sats
                        val satsLong = amountInput.replace(",", "").toLongOrNull()
                        if (satsLong == null || satsLong <= 0) 0.0 else satsLong.toDouble()
                    }
                    else -> {
                        // Input is in BTC, convert to sats exactly.
                        parseBtcInputToSats(amountInput)?.toDouble() ?: 0.0
                    }
                }
            } catch (_: Exception) {
                0.0
            }
        }

    // Available to spend - selected coin-control UTXOs, else all unfrozen UTXOs
    // (Balance screen still shows full wallet total including frozen).
    val availableSats =
        remember(selectedUtxos.toList(), spendableUtxos, walletState.balanceSats) {
            if (selectedUtxos.isNotEmpty()) {
                selectedUtxos.sumOf { it.amountSats.toLong() }
            } else {
                spendableUtxos.sumOf { it.amountSats.toLong() }
            }
        }
    // Build multi-recipient list for fee estimation
    val multiRecipientList =
        remember(multiRecipients.toList(), useSats, isUsdMode, btcPrice) {
            multiRecipients.mapNotNull { (addr, amt) ->
                val addrErr = validateBitcoinAddress(addr)
                if (addr.isNotBlank() && addrErr == null && amt.isNotBlank()) {
                    val sats =
                        try {
                            when {
                                isUsdMode && btcPrice != null && btcPrice > 0 -> {
                                    val fiat = amt.toDoubleOrNull() ?: 0.0
                                    if (!fiat.isFinite() || fiat <= 0.0) 0UL
                                    else {
                                        val raw = (fiat / btcPrice) * 100_000_000
                                        if (!raw.isFinite() || raw <= 0.0 || raw > Long.MAX_VALUE.toDouble()) 0UL
                                        else raw.roundToLong().takeIf { it > 0 }?.toULong() ?: 0UL
                                    }
                                }
                                useSats -> amt.replace(",", "").toLongOrNull()?.takeIf { it > 0 }?.toULong() ?: 0UL
                                else ->
                                    parseBtcInputToSats(amt)?.takeIf { it > 0L }?.toULong() ?: 0UL
                            }
                        } catch (_: Exception) {
                            0UL
                        }
                    if (sats > 0UL) Recipient(addr, sats) else null
                } else {
                    null
                }
            }
        }
    val multiTotalSats = multiRecipientList.sumOf { it.amountSats.toLong() }

    // Fee estimation from BDK dry-run (sole source of truth)
    // The dry-run builds a real PSBT via TxBuilder.finish(), giving exact fees,
    // vBytes, change, and input count. No heuristic guessing needed.
    val dryRunOk = dryRunResult != null && !dryRunResult.isError
    val dryRunError = dryRunResult?.error
    val estimatedFeeSats = if (dryRunOk) dryRunResult.feeSats else null
    val estimatedVBytes = if (dryRunOk) dryRunResult.txVBytes else null

    // --- Single-mode - trigger BDK dry-run when address, amount, fee rate, or Payjoin toggle changes ---
    LaunchedEffect(recipientAddress, amountSats, feeRate, selectedUtxoSnapshot, isMaxMode, isMultiMode, isPayjoinSendActive) {
        if (isMultiMode) return@LaunchedEffect // handled by the multi-mode effect below
        if (!walletState.isInitialized) {
            onClearDryRun()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(150.milliseconds)
        if (isAddressValid && (amountSats > 0 || isMaxMode)) {
            onEstimateFee(
                recipientAddress,
                amountSats.roundToLong().toULong(),
                feeRate,
                selectedUtxoSnapshot.ifEmpty { null },
                isMaxMode,
                isPayjoinSendActive,
            )
        } else {
            onClearDryRun()
        }
    }

    // --- Multi-mode - trigger BDK dry-run when recipients or fee rate changes ---
    LaunchedEffect(multiRecipientList, feeRate, selectedUtxoSnapshot, isMultiMode) {
        if (!isMultiMode) return@LaunchedEffect // handled by the single-mode effect above
        if (!walletState.isInitialized) {
            onClearDryRun()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(150.milliseconds)
        if (multiRecipientList.isNotEmpty()) {
            onEstimateFeeMulti(
                multiRecipientList,
                feeRate,
                selectedUtxoSnapshot.ifEmpty { null },
            )
        } else {
            onClearDryRun()
        }
    }

    // Clear dry-run when switching modes so stale results don't linger.
    // Use a ref to skip the initial composition; only clear on actual mode switches.
    val prevMultiMode = remember { mutableStateOf(isMultiMode) }
    LaunchedEffect(isMultiMode) {
        if (prevMultiMode.value != isMultiMode) {
            prevMultiMode.value = isMultiMode
            onClearDryRun()
        }
    }

    val totalSpend = amountSats.roundToLong() + (estimatedFeeSats ?: 0L)
    val remainingAfterSend =
        if (amountSats > 0 && estimatedFeeSats != null) {
            maxOf(0L, availableSats - totalSpend)
        } else {
            availableSats
        }

    val isPayjoinBlockedByReqPj =
        payjoinRequired && (!canUsePayjoin || !usePayjoin)

    val canOpenReview =
        !isPayjoinBlockedByReqPj &&
            canOpenBitcoinSendReview(
                walletInitialized = walletState.isInitialized,
                isConnected = uiState.isConnected,
                isWatchOnly = isWatchOnly,
                isMultiMode = isMultiMode,
                isAddressValid = isAddressValid,
                amountSats = amountSats,
                isMaxMode = isMaxMode,
                multiRecipientCount = multiRecipientList.size,
                hasDryRunError = dryRunError != null,
                isSending = uiState.isSending || payjoinState.isSendingPayjoin,
            )

    // --- Max mode - update displayed amount when dry-run returns exact recipient amount ---
    LaunchedEffect(feeRate, availableSats, isMaxMode, dryRunResult, selectedUtxoSnapshot, useSats) {
        if (isMaxMode && !isMultiMode) {
            val maxSats =
                if (dryRunOk) {
                    dryRunResult.recipientAmountSats
                } else {
                    // Rough estimate while dry-run is pending
                        maxOf(0L, availableSats - kotlin.math.ceil(feeRate * 150.0).toLong())
                }
            amountInput =
                when {
                    useSats -> maxSats.toString()
                    else -> formatBtc(maxSats.toULong())
                }
        }
    }

    // Coin Control Dialog
    if (showCoinControl) {
        CoinControlDialog(
            utxos = spendableUtxos,
            selectedUtxos = selectedUtxos,
            useSats = useSats,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            spendUnconfirmed = spendUnconfirmed,
            dateFormat = dateFormat,
            onUtxoToggle = { utxo ->
                toggleCoinControlSelection(selectedUtxos, utxo)
            },
            onSelectAll = {
                selectedUtxos.clear()
                val selectableUtxos = if (spendUnconfirmed) spendableUtxos else spendableUtxos.filter { it.isConfirmed }
                selectedUtxos.addAll(selectableUtxos)
            },
            onClearAll = {
                selectedUtxos.clear()
            },
            onDismiss = { showCoinControl = false },
        )
    }

    // Multi-recipient editing dialog
    if (showMultiDialog) {
        MultiRecipientDialog(
            recipients = multiRecipients,
            useSats = useSats,
            isUsdMode = isUsdMode,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            availableSats = availableSats,
            estimatedFeeSats = estimatedFeeSats,
            dryRunError = dryRunError,
            validRecipientCount = multiRecipientList.size,
            totalSendingSats = multiTotalSats,
            onFieldEdited = onClearExternalOriginNotice,
            onDone = { showMultiDialog = false },
            onDismiss = { showMultiDialog = false },
        )
    }

    // QR Scanner Dialog
    if (showQrScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                val normalizedCode = code.trim()
                if (onHandleScannedInput(normalizedCode)) {
                    showQrScanner = false
                    return@QrScannerDialog
                }

                val bip21 =
                    try {
                        parseBip21Uri(normalizedCode)
                    } catch (_: IllegalArgumentException) {
                        // BIP21 had duplicate parameter keys - fall back to the
                        // raw input so the address validator rejects it and
                        // does not auto-populate amount/label from a tampered URI.
                        recipientAddress = normalizedCode
                        payjoinUri = null
                        payjoinRequired = false
                        showQrScanner = false
                        return@QrScannerDialog
                    }
                recipientAddress = bip21.address
                payjoinUri = bip21.payjoinUri
                payjoinRequired = bip21.payjoinRequired
                usePayjoin = true

                // Set amount if present in URI
                bip21.amountSats?.let { amountSats ->
                    isMaxMode = false
                    isUsdMode = false
                    amountInput =
                        if (useSats) {
                            amountSats.toString()
                        } else {
                            formatBtcFromSats(amountSats)
                        }
                }

                // Set label if present in URI
                bip21.label?.let { label ->
                    labelText = label
                    showLabelField = true
                }

                showQrScanner = false
            },
            onDismiss = { showQrScanner = false },
        )
    }

    // Send Confirmation Dialog
    // Keep the dialog open on success so the payment confirmation is actually seen.
    var wasSending by remember { mutableStateOf(false) }
    var sendSuccess by remember { mutableStateOf<SendSuccessInfo?>(null) }
    // Actual fee of the signed transaction, captured before the ViewModel
    // clears the signed state on broadcast success, so the success screen
    // reports the fee that was broadcast rather than the preview estimate.
    var lastSignedFeeSats by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(sendSigningState.signed) {
        sendSigningState.signed?.let { lastSignedFeeSats = it.feeSats }
    }
    val successFeeLabel = stringResource(R.string.loc_f72cc482)
    val successTotalLabel = stringResource(R.string.loc_03eece5a)
    val multiRecipientCountLabel =
        pluralStringResource(
            R.plurals.liquid_recipients_count_format,
            multiRecipientList.size.coerceAtLeast(1),
            multiRecipientList.size.coerceAtLeast(1),
        )
    LaunchedEffect(uiState.isSending, uiState.error, isWatchOnly, dryRunResult) {
        if (wasSending && !uiState.isSending) {
            if (!isWatchOnly && uiState.error == null) {
                val feeSats =
                    lastSignedFeeSats?.coerceAtLeast(0L)
                        ?: dryRunResult?.feeSats?.coerceAtLeast(0L)
                        ?: 0L
                val sentSats =
                    if (isMultiMode) {
                        multiRecipientList.sumOf { it.amountSats.toLong() }
                    } else {
                        amountSats.roundToLong()
                    }
                sendSuccess =
                    SendSuccessInfo(
                        amountText =
                            formatAmount(
                                sentSats.coerceAtLeast(0L).toULong(),
                                useSats,
                                includeUnit = true,
                            ),
                        recipient =
                            if (isMultiMode) {
                                multiRecipientCountLabel
                            } else {
                                abbreviateReviewAddress(recipientAddress)
                            },
                        lines =
                            buildList {
                                if (feeSats > 0) {
                                    add(
                                        SendReceiptLine(
                                            label = successFeeLabel,
                                            value = formatAmount(feeSats.toULong(), useSats, includeUnit = true),
                                            valueColor = BitcoinOrange,
                                            valueSubtext =
                                                reviewUsdSubtext(feeSats, btcPrice, fiatCurrency, privacyMode),
                                        ),
                                    )
                                }
                                add(
                                    SendReceiptLine(
                                        label = successTotalLabel,
                                        value =
                                            formatAmount(
                                                (sentSats + feeSats).coerceAtLeast(0L).toULong(),
                                                useSats,
                                                includeUnit = true,
                                            ),
                                        emphasize = true,
                                        valueSubtext =
                                            reviewUsdSubtext(
                                                sentSats + feeSats,
                                                btcPrice,
                                                fiatCurrency,
                                                privacyMode,
                                            ),
                                    ),
                                )
                            },
                        amountFiatText =
                            reviewUsdSubtext(sentSats.coerceAtLeast(0L), btcPrice, fiatCurrency, privacyMode),
                    )
                lastSignedFeeSats = null
                clearLocalSendForm()
            } else if (isWatchOnly) {
                showConfirmDialog = false
            }
            // Hot-wallet broadcast error: keep the review open (with the
            // signed transaction retained) so the user can retry the exact
            // same signed bytes or dismiss to discard them.
        }
        wasSending = uiState.isSending
    }

    if (showConfirmDialog) {
        val confirmAddress = recipientAddress
        val confirmAmountSats = amountSats.roundToLong().toULong()
        val confirmFeeRate = feeRate
        val confirmIsMaxMode = isMaxMode
        val confirmRecipients = multiRecipientList.toList()
        val utxoSelection = if (selectedUtxos.isNotEmpty()) selectedUtxos.toList() else null
        val txLabel = if (showLabelField && labelText.isNotBlank()) labelText else null

        if (isMultiMode) {
            // Multi-recipient confirmation
            MultiRecipientConfirmationDialog(
                recipients = confirmRecipients,
                useSats = useSats,
                btcPrice = btcPrice,
                fiatCurrency = fiatCurrency,
                selectedUtxos = utxoSelection,
                privacyMode = privacyMode,
                isWatchOnly = isWatchOnly,
                dryRunResult = dryRunResult,
                isPreviewLoading = isDryRunInProgress,
                label = txLabel,
                isSending = uiState.isSending,
                sendStatus = uiState.sendStatus,
                isSigning = sendSigningState.isSigning,
                isSigned = sendSigningState.signed != null,
                signedBase64 = sendSigningState.signed?.signedPsbtBase64,
                signedFeeSats = sendSigningState.signed?.feeSats,
                signedVsize = sendSigningState.signed?.vsize,
                signError = sendSigningState.error,
                onSign = {
                    onSignSendMulti(
                        confirmRecipients,
                        confirmFeeRate,
                        utxoSelection,
                        dryRunResult?.feeSats,
                    )
                },
                onUnsign = {
                    lastSignedFeeSats = null
                    onClearSignedSend()
                },
                onLoadUnsigned = {
                    sendSigningState.signed?.unsignedPsbtBase64
                        ?: onExportUnsignedMulti(
                            confirmRecipients,
                            confirmFeeRate,
                            utxoSelection,
                        )
                },
                onConfirm = {
                    if (isWatchOnly) {
                        showConfirmDialog = false
                        onCreatePsbtMulti(
                            confirmRecipients,
                            confirmFeeRate,
                            utxoSelection,
                            txLabel,
                            dryRunResult?.feeSats,
                        )
                    } else {
                        onBroadcastSignedSend(txLabel)
                    }
                },
                onDismiss = {
                    if (!uiState.isSending && !sendSigningState.isSigning) {
                        onClearSignedSend()
                        showConfirmDialog = false
                        if (sendSuccess != null) {
                            sendSuccess = null
                            onSendComplete()
                        }
                    }
                },
                success = sendSuccess,
                onSuccessDone = {
                    showConfirmDialog = false
                    sendSuccess = null
                    onSendComplete()
                },
            )
        } else {
            // Single-recipient confirmation
            val activePayjoinUri = payjoinUri
            val sendViaPayjoin = isPayjoinSendActive && !activePayjoinUri.isNullOrBlank()
            SendConfirmationDialog(
                recipientAddress = confirmAddress,
                amountSats = confirmAmountSats,
                selectedUtxos = utxoSelection,
                useSats = useSats,
                btcPrice = btcPrice,
                fiatCurrency = fiatCurrency,
                privacyMode = privacyMode,
                label = txLabel,
                isSelfTransfer = isSelfTransfer,
                isWatchOnly = isWatchOnly,
                isPayjoin = sendViaPayjoin,
                dryRunResult = dryRunResult,
                isPreviewLoading = isDryRunInProgress,
                isSending = uiState.isSending || payjoinState.isSendingPayjoin,
                sendStatus = uiState.sendStatus,
                isSigning = sendSigningState.isSigning,
                isSigned = sendSigningState.signed != null,
                signedBase64 = sendSigningState.signed?.signedPsbtBase64,
                signedFeeSats = sendSigningState.signed?.feeSats,
                signedVsize = sendSigningState.signed?.vsize,
                signError = sendSigningState.error,
                onSign = {
                    onSignSend(
                        confirmAddress,
                        // Sign the exact reviewed amount (max-send is resolved by the dry run).
                        if (confirmIsMaxMode) {
                            dryRunResult?.recipientAmountSats?.toULong() ?: confirmAmountSats
                        } else {
                            confirmAmountSats
                        },
                        confirmFeeRate,
                        utxoSelection,
                        dryRunResult?.feeSats,
                        sendViaPayjoin,
                    )
                },
                onUnsign = {
                    lastSignedFeeSats = null
                    onClearSignedSend()
                },
                onLoadUnsigned = {
                    sendSigningState.signed?.unsignedPsbtBase64
                        ?: onExportUnsigned(
                            confirmAddress,
                            if (confirmIsMaxMode) {
                                dryRunResult?.recipientAmountSats?.toULong() ?: confirmAmountSats
                            } else {
                                confirmAmountSats
                            },
                            confirmFeeRate,
                            utxoSelection,
                            sendViaPayjoin,
                        )
                },
                onConfirm = {
                    if (isWatchOnly) {
                        showConfirmDialog = false
                        onCreatePsbt(
                            confirmAddress,
                            confirmAmountSats,
                            confirmFeeRate,
                            utxoSelection,
                            txLabel,
                            confirmIsMaxMode,
                            dryRunResult?.feeSats,
                        )
                    } else if (sendViaPayjoin) {
                        onStartPayjoinSend(
                            activePayjoinUri.orEmpty(),
                            confirmFeeRate,
                            txLabel,
                            payjoinRequired,
                        ) {
                            showConfirmDialog = false
                            clearLocalSendForm()
                        }
                    } else {
                        onBroadcastSignedSend(txLabel)
                    }
                },
                onDismiss = {
                    if (!uiState.isSending && !payjoinState.isSendingPayjoin && !sendSigningState.isSigning) {
                        onClearSignedSend()
                        showConfirmDialog = false
                        if (sendSuccess != null) {
                            sendSuccess = null
                            onSendComplete()
                        }
                    }
                },
                success = sendSuccess,
                onSuccessDone = {
                    showConfirmDialog = false
                    sendSuccess = null
                    onSendComplete()
                },
            )
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        payjoinState.activeSenderSession?.takeIf { it.walletId == walletState.activeWallet?.id }?.let { activeSession ->
            PayjoinSenderSessionCard(
                session = activeSession,
                onApproveProposal = { onApprovePayjoinProposal(activeSession.sessionId) },
                onBroadcastFallback = { onBroadcastPayjoinFallback(activeSession.sessionId) },
                onCancelSession = { onCancelPayjoinSession(activeSession.sessionId) },
                onDismiss = onDismissPayjoinSession,
                useSats = useSats,
                privacyMode = privacyMode,
                btcPrice = btcPrice,
                fiatCurrency = fiatCurrency,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Send Form Card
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
                        .padding(16.dp),
            ) {
                // Header with title, NFC indicator, and coin control button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.loc_a274c658),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (isNfcReaderActive) {
                            val nfcStatusLabel =
                                when (nfcReaderState) {
                                    NfcReaderUiState.Inactive,
                                    NfcReaderUiState.Ready,
                                    -> stringResource(R.string.nfc_status_receive_ready)
                                    NfcReaderUiState.Detecting -> stringResource(R.string.nfc_status_detecting)
                                    NfcReaderUiState.Received -> stringResource(R.string.nfc_status_received)
                                }
                            val nfcStatusColor =
                                if (nfcReaderState == NfcReaderUiState.Detecting) {
                                    BitcoinOrange
                                } else {
                                    SuccessGreen
                                }
                            NfcStatusIndicator(
                                label = nfcStatusLabel,
                                contentDescription = nfcStatusLabel,
                                modifier = Modifier.padding(top = 2.dp),
                                color = nfcStatusColor,
                            )
                        }
                    }

                    // Coin Control button in header
                    val hasUtxos = spendableUtxos.isNotEmpty()
                    val isActive = selectedUtxos.isNotEmpty()
                    val isEnabled = walletState.isInitialized && hasUtxos
                    Card(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = isEnabled) { showCoinControl = true },
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = if (isActive) BitcoinOrange.copy(alpha = 0.15f) else DarkSurface,
                            ),
                        border = BorderStroke(1.dp, if (isActive) BitcoinOrange else BorderColor),
                    ) {
                        Text(
                            text =
                                if (isActive) {
                                    "${stringResource(R.string.send_utxos_selected_prefix)} (${selectedUtxos.size})"
                                } else {
                                    stringResource(R.string.loc_002b1ce2)
                                },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isActive) BitcoinOrange else if (hasUtxos) TextSecondary else TextSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (externalOriginOrigin != null) {
                    SendExternalOriginBanner(origin = externalOriginOrigin)
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Recipient Address header with Multiple toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.loc_eaf579ea),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    MultiRecipientToggleChip(
                        isMultiMode = isMultiMode,
                        enabled = walletState.isInitialized && !payjoinRequired,
                        accentColor = BitcoinOrange,
                        onClick = {
                            if (!isMultiMode) {
                                isMultiMode = true
                                isMaxMode = false
                                multiRecipients.clear()
                                if (recipientAddress.isNotBlank() || amountInput.isNotBlank()) {
                                    multiRecipients.add(Pair(recipientAddress, amountInput))
                                }
                                multiRecipients.add(Pair("", ""))
                                if (multiRecipients.size < 2) multiRecipients.add(Pair("", ""))
                                showMultiDialog = true
                            } else {
                                isMultiMode = false
                                multiRecipients.clear()
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                if (isMultiMode) {
                    RecipientsSummaryCard(
                        modifier = Modifier.clickable { showMultiDialog = true },
                        accentColor = BitcoinOrange,
                        borderColor = BorderColor,
                        onAddRecipient = {
                            multiRecipients.add(Pair("", ""))
                            showMultiDialog = true
                        },
                    ) {
                            if (multiRecipientList.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.loc_2e7d2d6a),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary.copy(alpha = 0.5f),
                                )
                            } else {
                                multiRecipientList.forEachIndexed { i, r ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = r.address.take(10) + "..." + r.address.takeLast(6),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (privacyMode) HIDDEN_AMOUNT else formatAmount(r.amountSats, useSats) + if (useSats) " sats" else " BTC",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BitcoinOrange,
                                        )
                                    }
                                    if (i < multiRecipientList.lastIndex) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text =
                                            pluralStringResource(
                                                R.plurals.send_total_recipients_format,
                                                multiRecipientList.size,
                                                multiRecipientList.size,
                                            ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = if (privacyMode) HIDDEN_AMOUNT else formatAmount(multiTotalSats.toULong(), useSats) + if (useSats) " sats" else " BTC",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.loc_d98e9517),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary.copy(alpha = 0.6f),
                    )

                    // --- Multi-recipient balance & fee summary ---
                    Spacer(modifier = Modifier.height(12.dp))

                    // Show dry-run error (insufficient funds, dust, etc.)
                    if (multiRecipientList.isNotEmpty() && dryRunError != null) {
                        Text(
                            text = dryRunError,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningYellow,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    val multiFeeSats = estimatedFeeSats ?: 0L
                    val multiTotalWithFee = multiTotalSats + multiFeeSats
                    val multiRemaining = availableSats - multiTotalWithFee
                    val multiOverBudget = multiRemaining < 0 && multiRecipientList.isNotEmpty()

                    // Available row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_277e2626),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text =
                                    if (privacyMode) {
                                        HIDDEN_AMOUNT
                                    } else {
                                        "${formatAmount(
                                            availableSats.toULong(),
                                            useSats,
                                        )} ${if (useSats) "sats" else "BTC"}"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            if (btcPrice != null && btcPrice > 0 && !privacyMode) {
                                Text(
                                    text =
                                        " · ${
                                            formatFiat(
                                                (availableSats.toDouble() / 100_000_000.0) * btcPrice,
                                                fiatCurrency,
                                            )
                                        }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary.copy(alpha = 0.7f),
                                )
                            }
                        }
                    }

                    // Fee row (only when dry-run has run)
                    if (estimatedFeeSats != null && multiRecipientList.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.loc_fea7157d),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text =
                                        if (privacyMode) {
                                            HIDDEN_AMOUNT
                                        } else {
                                            "${formatAmount(
                                                estimatedFeeSats.toULong(),
                                                useSats,
                                            )} ${if (useSats) "sats" else "BTC"}"
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BitcoinOrange,
                                )
                                if (estimatedVBytes != null) {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.send_estimated_vbytes_format,
                                                formatVBytes(estimatedVBytes),
                                            ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary.copy(alpha = 0.7f),
                                    )
                                }
                            }
                        }
                    }

                    // Remaining row
                    if (multiRecipientList.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.loc_2b1af52a),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Text(
                                text =
                                    if (privacyMode) {
                                        HIDDEN_AMOUNT
                                    } else {
                                        "${formatAmount(
                                            maxOf(0L, multiRemaining).toULong(),
                                            useSats,
                                        )} ${if (useSats) "sats" else "BTC"}"
                                    },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (multiOverBudget) AccentRed else TextSecondary,
                            )
                        }
                    }
                } else {
                    // Single recipient
                    val onRecipientInput: (String) -> Unit =
                        onRecipientInput@{ input ->
                            onClearExternalOriginNotice()
                            val normalizedInput = input.trim()
                            if (onHandleRecipientInput(normalizedInput)) {
                                return@onRecipientInput
                            }
                            if (normalizedInput.lowercase().startsWith("bitcoin:")) {
                                val bip21 =
                                    try {
                                        parseBip21Uri(normalizedInput)
                                    } catch (_: IllegalArgumentException) {
                                        // Duplicate keys - leave the raw input so
                                        // address validation flags it as invalid.
                                        recipientAddress = normalizedInput
                                        payjoinUri = null
                                        payjoinRequired = false
                                        null
                                    }
                                if (bip21 != null) {
                                    recipientAddress = bip21.address
                                    payjoinUri = bip21.payjoinUri
                                    payjoinRequired = bip21.payjoinRequired
                                    usePayjoin = true
                                    bip21.amountSats?.let { amountSats ->
                                        isMaxMode = false
                                        isUsdMode = false
                                        amountInput =
                                            if (useSats) {
                                                amountSats.toString()
                                            } else {
                                                formatBtcFromSats(amountSats)
                                            }
                                    }
                                    bip21.label?.let { label ->
                                        labelText = label
                                        showLabelField = true
                                    }
                                }
                            } else {
                                if (input.trim() != recipientAddress) {
                                    payjoinUri = null
                                    payjoinRequired = false
                                }
                                recipientAddress = input
                            }
                        }
                    IbisTextField(
                        value = recipientAddress,
                        onValueChange = onRecipientInput,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                stringResource(R.string.loc_a18fd453),
                                color = TextSecondary.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            ScanPasteIcons(
                                onScan = { showQrScanner = true },
                                onPaste = onRecipientInput,
                                tint = BitcoinOrange,
                                scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                            )
                        },
                        supportingText =
                            if (addressValidationError != null && recipientAddress.isNotBlank()) {
                                {
                                    Text(
                                        text = addressValidationError,
                                        color = AccentRed,
                                    )
                                }
                            } else {
                                null
                            },
                        isError = addressValidationError != null && recipientAddress.isNotBlank(),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (addressValidationError != null && recipientAddress.isNotBlank()) AccentRed else BitcoinOrange,
                                unfocusedBorderColor = if (addressValidationError != null && recipientAddress.isNotBlank()) AccentRed else BorderColor,
                                errorBorderColor = AccentRed,
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                cursorColor = BitcoinOrange,
                            ),
                        enabled = walletState.isInitialized,
                    )
                    if (addressValidationError == null && recipientAddress.isNotBlank()) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RecipientRailBadge(
                                label = stringResource(R.string.loc_197cebf2),
                                tint = BitcoinOrange,
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                RecipientAddressPreview(address = recipientAddress, topPadding = 0.dp)
                            }
                        }
                    }

                    if (!payjoinUri.isNullOrBlank() || payjoinRequired) {
                        val spIncompatibleMessage =
                            when {
                                isSilentPaymentRecipient -> stringResource(R.string.send_payjoin_sp_address_incompatible)
                                hasSelectedSilentPaymentUtxo -> stringResource(R.string.send_payjoin_sp_utxo_incompatible)
                                else -> null
                            }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (canUsePayjoin) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = !payjoinRequired) {
                                            usePayjoin = !usePayjoin
                                        }
                                        .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    StatusBadge(
                                        label = stringResource(R.string.payjoin_label),
                                        color = BitcoinOrange,
                                    )
                                    Text(
                                        text =
                                            if (payjoinRequired) {
                                                stringResource(R.string.send_payjoin_required)
                                            } else {
                                                stringResource(R.string.send_payjoin_toggle)
                                            },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                                SquareToggle(
                                    checked = usePayjoin || payjoinRequired,
                                    onCheckedChange = { checked ->
                                        if (!payjoinRequired) usePayjoin = checked
                                    },
                                    enabled = !payjoinRequired,
                                )
                            }
                        } else if (spIncompatibleMessage != null && payjoinEnabled && !isWatchOnly) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    StatusBadge(
                                        label = stringResource(R.string.payjoin_label),
                                        color = if (payjoinRequired) AccentRed else TextSecondary,
                                    )
                                    Text(
                                        text = spIncompatibleMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (payjoinRequired) AccentRed else TextSecondary,
                                    )
                                }
                                SquareToggle(
                                    checked = false,
                                    onCheckedChange = {},
                                    enabled = false,
                                )
                            }
                        } else if (payjoinRequired) {
                            Text(
                                text = stringResource(R.string.send_payjoin_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentRed,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Amount section (hidden in multi-recipient mode - each row has its own amount)
                if (!isMultiMode) {
                    // Amount label with USD toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AmountLabel(
                            useSats = useSats,
                            isUsdMode = isUsdMode,
                            fiatCurrency = fiatCurrency,
                        )
                        // Amount-mode cycle button: BTC -> Sats -> USD -> BTC
                        Card(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        cycleAmountModeInput(amountInput, isUsdMode, useSats, btcPrice)?.let { cycle ->
                                            amountInput = cycle.input
                                            isUsdMode = cycle.isUsdMode
                                            isMaxMode = false
                                            if (cycle.flipDenomination) useSats = !useSats
                                        }
                                    },
                            shape = RoundedCornerShape(8.dp),
                            colors =
                                CardDefaults.cardColors(
                                    containerColor = BitcoinOrange.copy(alpha = 0.15f),
                                ),
                            border = BorderStroke(1.dp, BitcoinOrange),
                        ) {
                            Text(
                                text =
                                    if (isUsdMode) {
                                        fiatCurrency
                                    } else if (useSats) {
                                        "Sats"
                                    } else {
                                        "BTC"
                                    },
                                style = MaterialTheme.typography.labelMedium,
                                color = BitcoinOrange,
                                modifier = Modifier.padding(IbisSpacing.RowCompact),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    // Calculate conversion text for display inside field
                    val conversionText =
                        if (amountInput.isNotEmpty() && amountSats > 0 && btcPrice != null && btcPrice > 0) {
                            val approxPrefix = stringResource(R.string.send_conversion_approx_prefix)
                            if (privacyMode) {
                                "$approxPrefix $HIDDEN_AMOUNT"
                            } else if (isUsdMode) {
                                val converted =
                                    formatAmount(amountSats.roundToLong().toULong(), useSats)
                                val unit =
                                    if (useSats) {
                                        stringResource(R.string.loc_9384ed0d)
                                    } else {
                                        "BTC"
                                    }
                                stringResource(R.string.send_conversion_approx_format, converted, unit)
                            } else {
                                val usdValue = (amountSats / 100_000_000.0) * btcPrice
                                "$approxPrefix ${formatFiat(usdValue, fiatCurrency)}"
                            }
                        } else {
                            null
                        }

                    IbisTextField(
                        value = amountInput,
                        onValueChange = { value ->
                            onClearExternalOriginNotice()
                            isMaxMode = false
                            when {
                                isUsdMode -> {
                                    // USD input - allow decimals up to 2 places
                                    if (value.isEmpty() || value.matches(AmountInputPatterns.TWO_DECIMAL_REGEX)) {
                                        amountInput = value
                                    }
                                }
                                useSats -> {
                                    if (value.isEmpty() || value.matches(AmountInputPatterns.INTEGER_REGEX)) {
                                        amountInput = value
                                    }
                                }
                                else -> {
                                    if (value.isEmpty() || value.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX)) {
                                        amountInput = value
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                when {
                                    isUsdMode -> "0.00"
                                    useSats -> "0"
                                    else -> "0.00000000"
                                },
                                color = TextSecondary.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        suffix =
                            if (conversionText != null) {
                                {
                                    Text(
                                        text = conversionText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = BitcoinOrange,
                                    )
                                }
                            } else {
                                null
                            },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (isMaxMode) BitcoinOrange else BorderColor,
                                unfocusedBorderColor = if (isMaxMode) BitcoinOrange else BorderColor,
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                cursorColor = BitcoinOrange,
                            ),
                        enabled = walletState.isInitialized,
                    )

                    // Show dry-run error (insufficient funds, dust limit, etc.)
                    if (amountInput.isNotBlank() && dryRunError != null && amountSats > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = dryRunError,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningYellow,
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    AvailableBalanceMaxRow(
                        amountText =
                            if (privacyMode) {
                                HIDDEN_AMOUNT
                            } else {
                                "${formatAmount(remainingAfterSend.toULong(), useSats)} ${if (useSats) "sats" else "BTC"}"
                            },
                        fiatText =
                            if (btcPrice != null && btcPrice > 0 && !privacyMode) {
                                val usdValue = (remainingAfterSend.toDouble() / 100_000_000.0) * btcPrice
                                " · ${formatFiat(usdValue, fiatCurrency)}"
                            } else {
                                null
                            },
                        accentColor = BitcoinOrange,
                        isMaxMode = isMaxMode,
                        maxEnabled = walletState.isInitialized && availableSats > 0,
                        onMaxClick = {
                            if (isMaxMode) {
                                isMaxMode = false
                                amountInput = ""
                            } else {
                                isMaxMode = true
                                isUsdMode = false
                                val roughMaxSats =
                                    maxOf(0L, availableSats - kotlin.math.ceil(feeRate * 150.0).toLong())
                                amountInput =
                                    when {
                                        useSats -> roughMaxSats.toString()
                                        else -> formatBtc(roughMaxSats.toULong())
                                    }
                            }
                        },
                    )
                } // end if (!isMultiMode)

                // Label row with button and inline field
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 0.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Card(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = walletState.isInitialized) { showLabelField = !showLabelField },
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor =
                                    if (showLabelField || labelText.isNotBlank()) {
                                        BitcoinOrange.copy(
                                            alpha = 0.15f,
                                        )
                                    } else {
                                        DarkSurface
                                    },
                            ),
                        border =
                            BorderStroke(
                                1.dp,
                                if (showLabelField || labelText.isNotBlank()) BitcoinOrange else BorderColor,
                            ),
                    ) {
                        Text(
                            text = stringResource(R.string.loc_cf667fec),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showLabelField || labelText.isNotBlank()) BitcoinOrange else TextSecondary,
                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                        )
                    }

                    if (showLabelField) {
                        IbisTextField(
                            value = labelText,
                            onValueChange = { labelText = it },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .padding(start = 8.dp),
                            placeholder = {
                                Text(
                                    stringResource(R.string.loc_642fdbfc),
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
                                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    cursorColor = BitcoinOrange,
                                ),
                            enabled = walletState.isInitialized,
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val showFeeEstimate = if (isMultiMode) multiRecipientList.isNotEmpty() else (amountSats > 0 || isMaxMode)
                github.aeonbtc.ibiswallet.ui.components.FeeRateSection(
                    feeEstimationState = feeEstimationState,
                    currentFeeRate = feeRate,
                    minFeeRate = minFeeRate,
                    onFeeRateChange = { feeRate = it },
                    onRefreshFees = onRefreshFees,
                    enabled = walletState.isInitialized,
                    estimatedFeeSats = if (showFeeEstimate) estimatedFeeSats else null,
                    estimatedVBytes = if (showFeeEstimate) estimatedVBytes else null,
                    useSats = useSats,
                    btcPrice = btcPrice,
                    privacyMode = privacyMode,
                    formatAmount = ::formatAmount,
                    formatUsd = ::formatUsd,
                    formatVBytesDisplay = ::formatVBytes,
                    hiddenAmount = HIDDEN_AMOUNT,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (!walletState.isInitialized) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = WarningYellow.copy(alpha = 0.1f),
                    ),
            ) {
                Text(
                    text = stringResource(R.string.loc_905c0d07),
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningYellow,
                    modifier = Modifier.padding(16.dp),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // ── Layer 1 send button (existing Bitcoin flow) ──
        val isButtonEnabled = canOpenReview

        IbisPrimaryButton(
            onClick = {
                if (requireCoinControl && selectedUtxos.isEmpty()) {
                    showCoinControl = true
                } else {
                    onClearSignedSend()
                    showConfirmDialog = true
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            enabled = isButtonEnabled,
            accentColor = BitcoinOrange,
        ) {
            if (uiState.isSending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = BitcoinOrange,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text =
                        if (isWatchOnly) {
                            stringResource(R.string.loc_35504dec)
                        } else {
                            stringResource(R.string.loc_81f5c0cf)
                        },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (!isWatchOnly) {
            Spacer(modifier = Modifier.height(IbisSpacing.OrDividerGap))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = BorderColor,
                )
                Text(
                    text = stringResource(R.string.loc_1db77587),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                HorizontalDivider(
                    modifier = Modifier.weight(1f),
                    color = BorderColor,
                )
            }

            Spacer(modifier = Modifier.height(IbisSpacing.OrDividerGap))

            IbisButton(
                onClick = onNavigateToSign,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.sign_button),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

private enum class L1SendPhase { Building, ComputingFee, Signing, Broadcasting }

private fun l1SendPhase(status: String?): L1SendPhase =
    when (status) {
        SendProgressStatus.COMPUTING_FEE -> L1SendPhase.ComputingFee
        SendProgressStatus.SIGNING -> L1SendPhase.Signing
        SendProgressStatus.BROADCASTING -> L1SendPhase.Broadcasting
        else -> L1SendPhase.Building
    }

@Composable
private fun BitcoinSendProgressContent(
    sendStatus: String?,
    amountText: String? = null,
    amountSubtext: String? = null,
    destination: String? = null,
) {
    val phase = l1SendPhase(sendStatus)
    val broadcasting = phase == L1SendPhase.Broadcasting

    amountText?.let { summaryAmount ->
        SendSummary(
            amountText = summaryAmount,
            amountSubtext = amountSubtext,
            accentColor = BitcoinOrange,
            destination = destination,
        )
        Spacer(modifier = Modifier.height(16.dp))
    }

    SendProgressSection(
        message = stringResource(R.string.l1_send_status_message),
        accentColor = BitcoinOrange,
        steps =
            listOf(
                SendStep(
                    title = stringResource(R.string.l1_send_status_step_review_title),
                    detail = stringResource(R.string.l1_send_status_step_review_detail),
                    state = SendStepState.Complete,
                ),
                SendStep(
                    title = stringResource(R.string.l1_send_status_step_sign_title),
                    detail =
                        when (phase) {
                            L1SendPhase.Building -> stringResource(R.string.send_progress_building)
                            L1SendPhase.ComputingFee -> stringResource(R.string.send_progress_computing_fee)
                            L1SendPhase.Signing -> stringResource(R.string.send_progress_signing)
                            L1SendPhase.Broadcasting ->
                                stringResource(R.string.l1_send_status_step_sign_detail)
                        },
                    state = if (broadcasting) SendStepState.Complete else SendStepState.Active,
                ),
                SendStep(
                    title = stringResource(R.string.l1_send_status_step_broadcast_title),
                    detail = stringResource(R.string.l1_send_status_step_broadcast_detail),
                    state = if (broadcasting) SendStepState.Active else SendStepState.Pending,
                ),
            ),
    )
}

/**
 * Coin Control Dialog - allows user to select specific UTXOs to spend
 */
@Composable
internal fun CoinControlDialog(
    utxos: List<UtxoInfo>,
    selectedUtxos: List<UtxoInfo>,
    useSats: Boolean,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    spendUnconfirmed: Boolean = true,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    onUtxoToggle: (UtxoInfo) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val totalSelected = selectedUtxos.sumOf { it.amountSats.toLong() }.toULong()
    val selectedOutpoints =
        remember(selectedUtxos.toList()) {
            selectedUtxos.mapTo(hashSetOf()) { it.outpoint }
        }
    var searchQuery by remember { mutableStateOf("") }
    val filteredUtxos = remember(utxos, searchQuery) { filterCoinControlUtxos(utxos, searchQuery) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = DarkSurface,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.loc_002b1ce2),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(modifier = Modifier.height(8.dp))

                val totalSelectedText =
                    if (selectedUtxos.isNotEmpty()) {
                        if (privacyMode) {
                            stringResource(
                                R.string.coin_control_selected_summary_format,
                                selectedUtxos.size,
                                HIDDEN_AMOUNT,
                            )
                        } else {
                            val amountPart = formatAmount(totalSelected, useSats, includeUnit = true)
                            val baseText =
                                stringResource(
                                    R.string.coin_control_selected_summary_format,
                                    selectedUtxos.size,
                                    amountPart,
                                )
                            if (btcPrice != null && btcPrice > 0) {
                                val usdValue = (totalSelected.toDouble() / 100_000_000.0) * btcPrice
                                "$baseText · ${formatFiat(usdValue, fiatCurrency)}"
                            } else {
                                baseText
                            }
                        }
                    } else {
                        stringResource(R.string.loc_2944f33c)
                    }
                Text(
                    text = totalSelectedText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selectedUtxos.isNotEmpty()) BitcoinOrange else TextSecondary,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = onSelectAll,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.loc_27833d8a), color = BitcoinOrange)
                    }
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.weight(1f),
                        enabled = selectedUtxos.isNotEmpty(),
                    ) {
                        Text(
                            stringResource(R.string.loc_4340d39b),
                            color = if (selectedUtxos.isNotEmpty()) TextSecondary else TextSecondary.copy(alpha = 0.5f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                CoinControlSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    accentColor = BitcoinOrange,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredUtxos.isEmpty()) {
                    Text(
                        text = stringResource(R.string.loc_3a296c42),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }

                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredUtxos, key = { it.outpoint }) { utxo ->
                        CoinControlUtxoCard(
                            utxo = utxo,
                            isSelected = selectedOutpoints.contains(utxo.outpoint),
                            isDisabled = !utxo.isConfirmed && !spendUnconfirmed,
                            useSats = useSats,
                            accentColor = BitcoinOrange,
                            onToggle = { onUtxoToggle(utxo) },
                            btcPrice = btcPrice,
                            fiatCurrency = fiatCurrency,
                            privacyMode = privacyMode,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                IbisPrimaryButton(
                    onClick = onDismiss,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    accentColor = BitcoinOrange,
                ) {
                    Text(
                        text = stringResource(R.string.loc_b01f4f95),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}

/**
 * Warning shown in send review when manually selected inputs include
 * suspected dust. Spending dust together with other coins links them
 * on-chain (common-input-ownership) - this is the dusting attack payoff.
 */
@Composable
private fun DustSpendWarning(selectedUtxos: List<UtxoInfo>?) {
    val dustCount = selectedUtxos?.count { it.isSuspectedDust } ?: 0
    if (dustCount <= 0) return
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(WarningYellow.copy(alpha = 0.12f))
                .padding(IbisSpacing.RowStandard),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = WarningYellow,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text =
                if (dustCount == 1) {
                    stringResource(R.string.dust_send_warning_single)
                } else {
                    pluralStringResource(
                        R.plurals.dust_send_warning_format,
                        dustCount,
                        dustCount,
                    )
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
}

/**
 * Send Confirmation Dialog - shows transaction details before sending
 */
@Composable
private fun SendConfirmationDialog(
    recipientAddress: String,
    amountSats: ULong,
    selectedUtxos: List<UtxoInfo>?,
    useSats: Boolean,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    label: String? = null,
    isSelfTransfer: Boolean = false,
    isWatchOnly: Boolean = false,
    isPayjoin: Boolean = false,
    dryRunResult: DryRunResult? = null,
    isPreviewLoading: Boolean = false,
    isSending: Boolean = false,
    sendStatus: String? = null,
    isSigning: Boolean = false,
    isSigned: Boolean = false,
    signedBase64: String? = null,
    signedFeeSats: Long? = null,
    signedVsize: Double? = null,
    signError: String? = null,
    onSign: () -> Unit = {},
    onUnsign: () -> Unit = {},
    onLoadUnsigned: suspend () -> String? = { null },
    success: SendSuccessInfo? = null,
    onSuccessDone: () -> Unit = {},
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isPreviewReady = dryRunResult != null && !dryRunResult.isError
    var showExportDialog by remember { mutableStateOf(false) }
    // Once signed, the signed transaction's actual fee replaces the preview
    // fee (signing can flip the ceiled vsize by a byte, shifting the fee by
    // roughly the fee rate). Change absorbs the difference.
    val previewFeeSats = dryRunResult?.feeSats ?: 0L
    val estimatedFeeSats = signedFeeSats?.coerceAtLeast(0L) ?: previewFeeSats
    val actualChangeSats =
        ((dryRunResult?.changeSats ?: 0L) - (estimatedFeeSats - previewFeeSats)).coerceAtLeast(0L)
    val changeAddress = dryRunResult?.changeAddress
    val hasChange = dryRunResult?.hasChange ?: false
    val totalSats = amountSats.toLong() + estimatedFeeSats
    val previewFeeRateSubtitle =
        dryRunResult
            ?.takeIf { !it.isError && it.effectiveFeeRate > 0.0 }
            ?.let { result ->
                if (result.txVBytes > 0.0) {
                    stringResource(
                        R.string.liquid_fee_rate_vbytes_format,
                        formatFeeRate(result.effectiveFeeRate),
                        formatVBytes(result.txVBytes),
                    )
                } else {
                    stringResource(
                        R.string.balance_fee_rate_format,
                        formatFeeRate(result.effectiveFeeRate),
                    )
                }
            }
    val feeRateSubtitle =
        if (signedFeeSats != null && signedVsize != null && signedVsize > 0.0) {
            stringResource(
                R.string.liquid_fee_rate_vbytes_format,
                formatFeeRate(signedFeeSats.toDouble() / signedVsize),
                formatVBytes(signedVsize),
            )
        } else {
            previewFeeRateSubtitle
        }

    ScrollableDialogSurface(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = DarkSurface,
        actions = {
            if (success != null) {
                SendPrimaryButton(
                    text = stringResource(R.string.loc_d2c0aec0),
                    accentColor = BitcoinOrange,
                    onClick = onSuccessDone,
                )
            } else {
                if (!isWatchOnly) {
                    SignTransactionRow(
                        checked = isSigned,
                        enabled = !isSending && !isSigning && isPreviewReady,
                        isSigning = isSigning,
                        accentColor = BitcoinOrange,
                        onCheckedChange = { checked ->
                            if (checked) onSign() else onUnsign()
                        },
                    )
                    if (signError != null) {
                        Text(
                            text = signError,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentRed,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                IbisPrimaryButton(
                    onClick = onConfirm,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = !isSending && !isSigning && isPreviewReady && (isWatchOnly || isSigned),
                    accentColor = BitcoinOrange,
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = BitcoinOrange,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.loc_57cf7ca4),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text =
                                when {
                                    isWatchOnly -> stringResource(R.string.loc_1959e119)
                                    isPayjoin -> stringResource(R.string.send_payjoin_action)
                                    else -> stringResource(R.string.send_transaction)
                                },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))

                IbisButton(
                    onClick = onDismiss,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = !isSending && !isSigning,
                ) {
                    Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) {
                ReviewTransactionHeader(
                    title =
                        if (success != null) {
                            stringResource(R.string.send_success_title)
                        } else if (isSending) {
                            stringResource(R.string.l1_send_status_title)
                        } else if (isWatchOnly) {
                            stringResource(R.string.loc_35504dec)
                        } else {
                            stringResource(R.string.loc_81f5c0cf)
                        },
                    accentColor = BitcoinOrange,
                    showExport = !isWatchOnly && success == null && !isSending,
                    exportEnabled = !isSending && !isSigning && isPreviewReady,
                    onExport = { showExportDialog = true },
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (success != null) {
                    SendSuccessSection(
                        amountText = success.amountText,
                        accentColor = BitcoinOrange,
                        recipient = success.recipient,
                        lines = success.lines,
                        amountFiatText = success.amountFiatText,
                    )
                    return@ScrollableDialogSurface
                }

                if (isSending) {
                    BitcoinSendProgressContent(
                        sendStatus = sendStatus,
                        amountText =
                            if (privacyMode) {
                                HIDDEN_AMOUNT
                            } else {
                                formatAmount(amountSats, useSats, includeUnit = true)
                            },
                        amountSubtext =
                            reviewUsdSubtext(amountSats.toLong(), btcPrice, fiatCurrency, privacyMode),
                        destination = abbreviateReviewAddress(recipientAddress),
                    )
                    return@ScrollableDialogSurface
                }

                // Recipient
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text =
                            if (isSelfTransfer) {
                                stringResource(R.string.loc_b85ab17d)
                            } else {
                                stringResource(R.string.loc_eaf579ea)
                            },
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                    if (isSelfTransfer) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.loc_1a2e163b),
                            style = MaterialTheme.typography.bodyLarge,
                            color = BorderColor,
                        )
                    }
                    if (isPayjoin) {
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = stringResource(R.string.payjoin_label),
                            color = BitcoinOrange,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = recipientAddress,
                    style = MaterialTheme.typography.bodyLarge,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (isPayjoin) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.send_payjoin_review_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }

                // Label (if provided)
                if (!label.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loc_cf667fec),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AccentTeal,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Divider
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BorderColor),
                )

                Spacer(modifier = Modifier.height(16.dp))

                DustSpendWarning(selectedUtxos = selectedUtxos)

                // Amount
                val reviewInputs = reviewInputLines(dryRunResult?.inputs, useSats, privacyMode)
                var reviewInputsExpanded by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.send_review_sending_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                        )
                        SendReviewInputsHeader(
                            count = reviewInputs.size,
                            expanded = reviewInputsExpanded,
                            onToggle = { reviewInputsExpanded = !reviewInputsExpanded },
                        )
                    }
                    SendReviewValueColumn(
                        primaryText =
                            if (privacyMode) {
                                HIDDEN_AMOUNT
                            } else {
                                "${if (isSelfTransfer) "+" else "-"}${formatAmount(
                                    amountSats,
                                    useSats,
                                )} ${if (useSats) "sats" else "BTC"}"
                            },
                        color = if (isSelfTransfer) SuccessGreen else AccentRed,
                        subtext = reviewUsdSubtext(amountSats.toLong(), btcPrice, fiatCurrency, privacyMode),
                    )
                }

                if (reviewInputsExpanded) {
                    SendReviewInputsList(inputs = reviewInputs)
                }

                Spacer(modifier = Modifier.height(12.dp))

                when {
                    isPreviewLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = BitcoinOrange,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.loc_8ffa41a4),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                    dryRunResult?.isError == true -> {
                        Text(
                            text = dryRunResult.error ?: "Transaction build failed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentRed,
                        )
                    }
                    else -> {
                        if (hasChange && actualChangeSats > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.loc_e09d7895),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = changeAddress?.let(::abbreviateReviewAddress) ?: "Wallet change",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = TextSecondary.copy(alpha = 0.7f),
                                    )
                                }
                                SendReviewValueColumn(
                                    primaryText =
                                        if (privacyMode) {
                                            HIDDEN_AMOUNT
                                        } else {
                                            "+${formatAmount(
                                                actualChangeSats.toULong(),
                                                useSats,
                                            )} ${if (useSats) "sats" else "BTC"}"
                                        },
                                    color = SuccessGreen,
                                    subtext = reviewUsdSubtext(actualChangeSats, btcPrice, fiatCurrency, privacyMode),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.send_review_network_fee_label),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondary,
                                )
                                feeRateSubtitle?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary.copy(alpha = 0.7f),
                                    )
                                }
                            }
                            SendReviewValueColumn(
                                primaryText =
                                    if (privacyMode) {
                                        HIDDEN_AMOUNT
                                    } else {
                                        "-${formatAmount(
                                            estimatedFeeSats.toULong(),
                                            useSats,
                                        )} ${if (useSats) "sats" else "BTC"}"
                                    },
                                color = BitcoinOrange,
                                subtext = reviewUsdSubtext(estimatedFeeSats, btcPrice, fiatCurrency, privacyMode),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(BorderColor),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.loc_03eece5a),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                            SendReviewValueColumn(
                                primaryText =
                                    if (privacyMode) {
                                        HIDDEN_AMOUNT
                                    } else {
                                        "-${formatAmount(
                                            if (isSelfTransfer) estimatedFeeSats.toULong() else totalSats.toULong(),
                                            useSats,
                                        )} ${if (useSats) "sats" else "BTC"}"
                                    },
                                color = AccentRed,
                                subtext =
                                    reviewUsdSubtext(
                                        if (isSelfTransfer) estimatedFeeSats else totalSats,
                                        btcPrice,
                                        fiatCurrency,
                                        privacyMode,
                                    ),
                                emphasize = true,
                            )
                        }

                        if (selectedUtxos != null && selectedUtxos.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text =
                                    pluralStringResource(
                                        R.plurals.loc_485306ed,
                                        selectedUtxos.size,
                                        selectedUtxos.size,
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                }
    }

    if (showExportDialog) {
        TransactionExportDialog(
            format = TransactionExportFormat.PSBT,
            loadUnsigned = onLoadUnsigned,
            signedBase64 = signedBase64,
            accentColor = BitcoinOrange,
            onDismiss = { showExportDialog = false },
        )
    }
}

private const val HIDDEN_AMOUNT = "****"

/**
 * Map the dry run's spent inputs to review rows, honouring the amount unit and
 * privacy mode. Rows without a resolved value omit the amount.
 */
private fun reviewInputLines(
    inputs: List<ReviewInput>?,
    useSats: Boolean,
    privacyMode: Boolean,
): List<ReviewInputLine> =
    inputs.orEmpty().map { input ->
        ReviewInputLine(
            outpoint = input.outpoint,
            amountText =
                input.amountSats?.let { amount ->
                    if (privacyMode) HIDDEN_AMOUNT else formatAmount(amount, useSats, includeUnit = true)
                },
        )
    }

/**
 * Parsed BIP21 URI data
 */
internal data class Bip21Uri(
    val address: String,
    val amountSats: Long? = null,
    val label: String? = null,
    val message: String? = null,
    val payjoinUri: String? = null,
    val payjoinRequired: Boolean = false,
)

/**
 * Parse a BIP21 URI or plain Bitcoin address.
 *
 * Format - `bitcoin:<address>[?amount=<amount>][&label=<label>][&message=<message>]`
 *
 * Throws [IllegalArgumentException] when the URI has a duplicated parameter
 * key (for example `amount=0.001&amount=10`). Silently accepting the
 * last-value-wins shape is a known QR/NFC tampering vector - a malicious QR can
 * embed a benign-looking visible amount followed by a much larger one and the
 * naive parser would route the bigger amount into the send screen. Callers
 * should catch this and either re-prompt the user or fall back to a plain
 * address path that fails the downstream address validation.
 */
internal fun parseBip21Uri(input: String): Bip21Uri {
    val trimmed = input.trim()

    // Check if it's a BIP21 URI
    if (!trimmed.lowercase().startsWith("bitcoin:")) {
        // Plain address
        return Bip21Uri(address = trimmed)
    }

    // Remove "bitcoin:" prefix (case-insensitive)
    val withoutPrefix = trimmed.substring(8)

    // Split address and query parameters
    val parts = withoutPrefix.split("?", limit = 2)
    val address = parts[0]

    if (parts.size == 1) {
        // No query parameters
        return Bip21Uri(address = address)
    }

    // Parse query parameters and reject duplicates before they can be silently
    // collapsed to a single value.
    val queryString = parts[1].substringBefore('#')
    val params = mutableMapOf<String, String>()
    for (param in queryString.split("&")) {
        if (param.isEmpty()) continue
        val keyValue = param.split("=", limit = 2)
        val key = keyValue[0].lowercase()
        if (key.isEmpty()) continue
        val value =
            if (keyValue.size > 1) {
                java.net.URLDecoder.decode(keyValue[1], "UTF-8")
            } else {
                ""
            }
        if (params.containsKey(key)) {
            throw IllegalArgumentException("Duplicate '$key' parameter in BIP21 URI")
        }
        params[key] = value
    }

    val pjParsed = PayjoinUriParser.parse(trimmed)
    return Bip21Uri(
        address = pjParsed?.address ?: address.substringBefore('#'),
        amountSats = pjParsed?.amountSats ?: params["amount"]?.let(::parseBip21AmountSats),
        label = pjParsed?.label ?: BitcoinUtils.sanitizeExternalLabel(params["label"]),
        message = pjParsed?.message ?: BitcoinUtils.sanitizeExternalLabel(params["message"]),
        payjoinUri = pjParsed?.takeIf { it.hasPayjoin }?.rawUri,
        payjoinRequired = pjParsed?.payjoinRequired == true,
    )
}

/**
 * Strict BIP21 amount parser - decimal BTC, max 8 decimal places, non-negative,
 * and within the 21M supply cap. Parsed directly to sats with BigDecimal so a
 * QR/NFC amount cannot be nudged by ±1 sat through binary floating point.
 */
private fun parseBip21AmountSats(raw: String): Long? {
    if (raw.length > 20 || !raw.matches(Regex("^\\d+(\\.\\d{1,8})?$"))) return null
    val btc = raw.toBigDecimalOrNull() ?: return null
    if (btc.signum() < 0 || btc > BigDecimal("21000000")) return null
    return runCatching {
        btc.setScale(8, RoundingMode.UNNECESSARY)
            .movePointRight(8)
            .longValueExact()
    }.getOrNull()
}

/** Exact BTC display from a sat amount (no binary floating-point formatting). */
private fun formatBtcFromSats(sats: Long): String =
    BigDecimal.valueOf(sats, 8).stripTrailingZeros().toPlainString()

/**
 * Validate a Bitcoin address checksum
 * Returns null if valid, or an error message if invalid
 */
internal fun validateBitcoinAddress(address: String): String? {
    if (address.isBlank()) return null // Empty is not an error yet

    val trimmed = address.trim()

    return when {
        // Silent payment address (BIP-352)
        trimmed.lowercase().startsWith("sp1") ->
            if (SilentPayment.isSilentPaymentAddress(trimmed)) null else "Invalid silent payment address"
        // Legacy P2PKH (starts with 1)
        trimmed.startsWith("1") -> validateBase58CheckAddress(trimmed)
        // Legacy P2SH (starts with 3)
        trimmed.startsWith("3") -> validateBase58CheckAddress(trimmed)
        // SegWit (starts with bc1q)
        trimmed.lowercase().startsWith("bc1q") -> validateBech32Address(trimmed, false)
        // Taproot (starts with bc1p)
        trimmed.lowercase().startsWith("bc1p") -> validateBech32Address(trimmed, true)
        // Unknown format
        else -> "Invalid address format"
    }
}

/**
 * Validate Base58Check encoded address (Legacy P2PKH and P2SH)
 */
private fun validateBase58CheckAddress(address: String): String? {
    val base58Alphabet = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"

    // Check length
    if (address.length !in 25..35) {
        return "Invalid address length"
    }

    // Check for invalid characters
    for (char in address) {
        if (char !in base58Alphabet) {
            return "Invalid character - $char"
        }
    }

    // Decode Base58
    var num = java.math.BigInteger.ZERO
    for (char in address) {
        val digit = base58Alphabet.indexOf(char)
        num = num.multiply(java.math.BigInteger.valueOf(58)).add(java.math.BigInteger.valueOf(digit.toLong()))
    }

    // Convert to bytes (25 bytes for standard address)
    val decoded = num.toByteArray()

    // Handle leading zeros in Base58
    val leadingZeros = address.takeWhile { it == '1' }.length
    val fullDecoded =
        ByteArray(leadingZeros) +
            if (decoded[0] == 0.toByte() && decoded.size > 25) {
                decoded.drop(1).toByteArray()
            } else {
                decoded
            }

    if (fullDecoded.size < 25) {
        return "Invalid address encoding"
    }

    // Split into payload and checksum
    val payload = fullDecoded.takeLast(25).take(21).toByteArray()
    val checksum = fullDecoded.takeLast(4).toByteArray()

    // Calculate expected checksum (double SHA256)
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val hash1 = digest.digest(payload)
    val hash2 = digest.digest(hash1)
    val expectedChecksum = hash2.take(4).toByteArray()

    return if (checksum.contentEquals(expectedChecksum)) {
        null // Valid
    } else {
        "Invalid checksum"
    }
}

/**
 * Validate Bech32/Bech32m encoded address (SegWit and Taproot)
 */
private fun validateBech32Address(
    address: String,
    isBech32m: Boolean,
): String? {
    val bech32Charset = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    val bech32mConst = 0x2bc830a3
    val bech32Const = 1

    val lower = address.lowercase()

    // Check for mixed case
    if (address != lower && address != address.uppercase()) {
        return "Mixed case not allowed"
    }

    // Find separator
    val separatorPos = lower.lastIndexOf('1')
    if (separatorPos < 1 || separatorPos + 7 > lower.length || lower.length > 90) {
        return "Invalid format"
    }

    val hrp = lower.take(separatorPos)
    val data = lower.substring(separatorPos + 1)

    // Check data characters
    val values = mutableListOf<Int>()
    for (char in data) {
        val index = bech32Charset.indexOf(char)
        if (index == -1) {
            return "Invalid character - $char"
        }
        values.add(index)
    }

    // Verify checksum using polymod
    fun polymod(values: List<Int>): Int {
        val generator = listOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)
        var chk = 1
        for (v in values) {
            val top = chk shr 25
            chk = ((chk and 0x1ffffff) shl 5) xor v
            for (i in 0 until 5) {
                if ((top shr i) and 1 == 1) {
                    chk = chk xor generator[i]
                }
            }
        }
        return chk
    }

    fun hrpExpand(hrp: String): List<Int> {
        val result = mutableListOf<Int>()
        for (char in hrp) {
            result.add(char.code shr 5)
        }
        result.add(0)
        for (char in hrp) {
            result.add(char.code and 31)
        }
        return result
    }

    val checksum = polymod(hrpExpand(hrp) + values)
    val expectedConst = if (isBech32m) bech32mConst else bech32Const

    return if (checksum == expectedConst) {
        null // Valid
    } else {
        "Invalid checksum"
    }
}

/**
 * Full-screen dialog for editing multiple recipients.
 * Scrollable list of address+amount rows with add/remove.
 */
@Composable
internal fun MultiRecipientDialog(
    recipients: MutableList<Pair<String, String>>,
    useSats: Boolean,
    isUsdMode: Boolean,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    availableSats: Long = 0L,
    estimatedFeeSats: Long? = null,
    dryRunError: String? = null,
    validRecipientCount: Int = 0,
    totalSendingSats: Long = 0L,
    accentColor: Color = BitcoinOrange,
    addressValidator: (String) -> String? = { addr -> validateBitcoinAddress(addr) },
    /** Optional QR parser for non-BIP21 rails (Ark/Spark). Defaults to BIP21 Bitcoin. */
    parseScannedCode: ((String) -> Pair<String, Long?>)? = null,
    sequentialNote: String? = null,
    addressPlaceholder: String? = null,
    onFieldEdited: () -> Unit = {},
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    // QR scanner state - index of recipient being scanned, -1 = none
    var qrScanRecipientIndex by remember { mutableIntStateOf(-1) }
    val resolvedAddressPlaceholder =
        addressPlaceholder ?: stringResource(R.string.loc_a18fd453)

    // Shared by the QR scanner and the paste button so both resolve BIP21 / custom
    // payloads identically.
    fun applyRecipientInput(
        index: Int,
        code: String,
    ) {
        if (index !in recipients.indices) return
        val currentAmt = recipients[index].second
        val custom = parseScannedCode?.invoke(code.trim())
        if (custom != null) {
            val (address, amountSats) = custom
            val amountStr =
                amountSats?.let { sats ->
                    when {
                        isUsdMode && btcPrice != null && btcPrice > 0 -> {
                            val usdAmount = (sats / 100_000_000.0) * btcPrice
                            String.format(Locale.US, "%.2f", usdAmount)
                        }
                        useSats -> sats.toString()
                        else ->
                            String.format(Locale.US, "%.8f", sats / 100_000_000.0)
                                .trimEnd('0')
                                .trimEnd('.')
                    }
                } ?: currentAmt
            recipients[index] = Pair(address, amountStr)
            return
        }
        val bip21 =
            try {
                parseBip21Uri(code)
            } catch (_: IllegalArgumentException) {
                // Tampered URI with duplicate params - stuff the raw
                // string into the address field and let validation
                // surface the failure.
                recipients[index] = Pair(code, currentAmt)
                return
            }
        recipients[index] = Pair(bip21.address, currentAmt)

        // Set amount if present in URI
        bip21.amountSats?.let { amountSats ->
            val amountStr = when {
                isUsdMode && btcPrice != null && btcPrice > 0 -> {
                    val usdAmount = (amountSats.toDouble() / 100_000_000.0) * btcPrice
                    String.format(Locale.US, "%.2f", usdAmount)
                }
                useSats -> amountSats.toString()
                else -> formatBtcFromSats(amountSats)
            }
            recipients[index] = Pair(bip21.address, amountStr)
        }
    }

    if (qrScanRecipientIndex >= 0) {
        QrScannerDialog(
            onCodeScanned = { code ->
                applyRecipientInput(qrScanRecipientIndex, code)
                qrScanRecipientIndex = -1
            },
            onDismiss = { qrScanRecipientIndex = -1 },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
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
                        .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.send_recipients_title_format, recipients.size),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    TextButton(onClick = onDone) {
                        Text(stringResource(R.string.loc_b01f4f95), color = accentColor)
                    }
                }

                if (!sequentialNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = sequentialNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable list of recipient rows
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                ) {
                    recipients.forEachIndexed { index, (addr, amt) ->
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.send_recipient_number_format, index + 1),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSecondary,
                                    )
                                    if (recipients.size > 2) {
                                        TextButton(
                                            onClick = { recipients.removeAt(index) },
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Text(
                                                stringResource(R.string.loc_6f2c1806),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = AccentRed,
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                IbisTextField(
                                    value = addr,
                                    onValueChange = { recipients[index] = Pair(it, amt); onFieldEdited() },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = {
                                        Text(
                                            resolvedAddressPlaceholder,
                                            color = TextSecondary.copy(alpha = 0.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    trailingIcon = {
                                        ScanPasteIcons(
                                            onScan = { qrScanRecipientIndex = index },
                                            onPaste = { text ->
                                                applyRecipientInput(index, text)
                                                onFieldEdited()
                                            },
                                            tint = accentColor,
                                            scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    colors =
                                        OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = BorderColor,
                                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                            cursorColor = accentColor,
                                        ),
                                )
                                if (addr.isNotBlank() && addressValidator(addr) == null) {
                                    RecipientAddressPreview(address = addr)
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                IbisTextField(
                                    value = amt,
                                    onValueChange = { value ->
                                        onFieldEdited()
                                        val filtered =
                                            when {
                                                isUsdMode -> if (value.isEmpty() || value.matches(AmountInputPatterns.TWO_DECIMAL_REGEX)) value else amt
                                                useSats -> if (value.isEmpty() || value.matches(AmountInputPatterns.INTEGER_REGEX)) value else amt
                                                else -> if (value.isEmpty() || value.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX)) value else amt
                                            }
                                        recipients[index] = Pair(addr, filtered)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = {
                                        Text(
                                            when {
                                                isUsdMode -> "${stringResource(R.string.loc_890d7574)} ($fiatCurrency)"
                                                useSats -> stringResource(R.string.loc_ba974c5f)
                                                else -> stringResource(R.string.loc_399e8a9a)
                                            },
                                            color = TextSecondary.copy(alpha = 0.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    colors =
                                        OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = BorderColor,
                                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                            cursorColor = accentColor,
                                        ),
                                )

                                // Show validation error for address
                                val addrErr = if (addr.isNotBlank()) addressValidator(addr) else null
                                if (addrErr != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = addrErr,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AccentRed,
                                    )
                                }
                            }
                        }

                        if (index < recipients.lastIndex) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Add Recipient button
                OutlinedButton(
                    onClick = { recipients.add(Pair("", "")) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, BorderColor),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.loc_a4657728),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                }

                // --- Balance / Fee footer ---
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BorderColor),
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Show dry-run error
                if (dryRunError != null && validRecipientCount > 0) {
                    Text(
                        text = dryRunError,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningYellow,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                val feeSats = estimatedFeeSats ?: 0L
                val totalWithFee = totalSendingSats + feeSats
                val remaining = availableSats - totalWithFee
                val overBudget = remaining < 0 && validRecipientCount > 0

                // Sending total
                if (validRecipientCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = pluralStringResource(
                                R.plurals.send_sending_recipients_format,
                                validRecipientCount,
                                validRecipientCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (privacyMode) HIDDEN_AMOUNT else formatAmount(totalSendingSats.toULong(), useSats) + if (useSats) " sats" else " BTC",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Fee
                if (estimatedFeeSats != null && validRecipientCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_fea7157d),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text = if (privacyMode) HIDDEN_AMOUNT else formatAmount(estimatedFeeSats.toULong(), useSats) + if (useSats) " sats" else " BTC",
                            style = MaterialTheme.typography.bodySmall,
                            color = accentColor,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }

                // Available
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.loc_277e2626),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = if (privacyMode) HIDDEN_AMOUNT else formatAmount(availableSats.toULong(), useSats) + if (useSats) " sats" else " BTC",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))

                // Remaining
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.loc_2b1af52a),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                    )
                    Text(
                        text = if (privacyMode) HIDDEN_AMOUNT else formatAmount(maxOf(0L, remaining).toULong(), useSats) + if (useSats) " sats" else " BTC",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (overBudget) AccentRed else SuccessGreen,
                    )
                }

                // Over-budget warning
                if (overBudget) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text =
                            stringResource(
                                R.string.loc_92b7b061,
                                formatAmount((-remaining).toULong(), useSats),
                                if (useSats) "sats" else "BTC",
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentRed,
                    )
                }
            }
        }
    }
}

/**
 * Confirmation dialog for multi-recipient transactions.
 */
@Composable
private fun MultiRecipientConfirmationDialog(
    recipients: List<Recipient>,
    useSats: Boolean,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    selectedUtxos: List<UtxoInfo>?,
    privacyMode: Boolean = false,
    isWatchOnly: Boolean = false,
    dryRunResult: DryRunResult? = null,
    isPreviewLoading: Boolean = false,
    label: String? = null,
    isSending: Boolean = false,
    sendStatus: String? = null,
    isSigning: Boolean = false,
    isSigned: Boolean = false,
    signedBase64: String? = null,
    signedFeeSats: Long? = null,
    signedVsize: Double? = null,
    signError: String? = null,
    onSign: () -> Unit = {},
    onUnsign: () -> Unit = {},
    onLoadUnsigned: suspend () -> String? = { null },
    success: SendSuccessInfo? = null,
    onSuccessDone: () -> Unit = {},
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isPreviewReady = dryRunResult != null && !dryRunResult.isError
    var showExportDialog by remember { mutableStateOf(false) }
    // Once signed, the signed transaction's actual fee replaces the preview
    // fee (see SendConfirmationDialog); change absorbs the difference.
    val previewFeeSats = dryRunResult?.feeSats ?: 0L
    val feeSats = signedFeeSats?.coerceAtLeast(0L) ?: previewFeeSats
    val changeSats =
        ((dryRunResult?.changeSats ?: 0L) - (feeSats - previewFeeSats)).coerceAtLeast(0L)
    val changeAddress = dryRunResult?.changeAddress
    val hasChange = dryRunResult?.hasChange ?: false
    val totalRecipientSats = recipients.sumOf { it.amountSats.toLong() }
    val totalSats = totalRecipientSats + feeSats
    val reviewInputs = reviewInputLines(dryRunResult?.inputs, useSats, privacyMode)
    val previewFeeRateSubtitle =
        dryRunResult
            ?.takeIf { !it.isError && it.effectiveFeeRate > 0.0 }
            ?.let { result ->
                if (result.txVBytes > 0.0) {
                    stringResource(
                        R.string.liquid_fee_rate_vbytes_format,
                        formatFeeRate(result.effectiveFeeRate),
                        formatVBytes(result.txVBytes),
                    )
                } else {
                    stringResource(
                        R.string.balance_fee_rate_format,
                        formatFeeRate(result.effectiveFeeRate),
                    )
                }
            }
    val feeRateSubtitle =
        if (signedFeeSats != null && signedVsize != null && signedVsize > 0.0) {
            stringResource(
                R.string.liquid_fee_rate_vbytes_format,
                formatFeeRate(signedFeeSats.toDouble() / signedVsize),
                formatVBytes(signedVsize),
            )
        } else {
            previewFeeRateSubtitle
        }

    ScrollableDialogSurface(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = DarkSurface,
        actions = {
            if (success != null) {
                SendPrimaryButton(
                    text = stringResource(R.string.loc_d2c0aec0),
                    accentColor = BitcoinOrange,
                    onClick = onSuccessDone,
                )
            } else {
                if (!isWatchOnly) {
                    SignTransactionRow(
                        checked = isSigned,
                        enabled = !isSending && !isSigning && isPreviewReady,
                        isSigning = isSigning,
                        accentColor = BitcoinOrange,
                        onCheckedChange = { checked ->
                            if (checked) onSign() else onUnsign()
                        },
                    )
                    if (signError != null) {
                        Text(
                            text = signError,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentRed,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                IbisPrimaryButton(
                    onClick = onConfirm,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = !isSending && !isSigning && isPreviewReady && (isWatchOnly || isSigned),
                    accentColor = BitcoinOrange,
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = BitcoinOrange,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.loc_57cf7ca4),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text =
                                if (isWatchOnly) {
                                    stringResource(R.string.loc_56459d9d)
                                } else {
                                    stringResource(R.string.send_transaction)
                                },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))

                IbisButton(
                    onClick = onDismiss,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = !isSending && !isSigning,
                ) {
                    Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                }
            }
        },
    ) {
                ReviewTransactionHeader(
                    title =
                        if (success != null) {
                            stringResource(R.string.send_success_title)
                        } else if (isSending) {
                            stringResource(R.string.l1_send_status_title)
                        } else if (isWatchOnly) {
                            stringResource(R.string.loc_d515634f)
                        } else {
                            stringResource(R.string.loc_8c7cfb7b)
                        },
                    accentColor = BitcoinOrange,
                    showExport = !isWatchOnly && success == null && !isSending,
                    exportEnabled = !isSending && !isSigning && isPreviewReady,
                    onExport = { showExportDialog = true },
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (success != null) {
                    SendSuccessSection(
                        amountText = success.amountText,
                        accentColor = BitcoinOrange,
                        recipient = success.recipient,
                        lines = success.lines,
                        amountFiatText = success.amountFiatText,
                    )
                    return@ScrollableDialogSurface
                }

                if (isSending) {
                    BitcoinSendProgressContent(
                        sendStatus = sendStatus,
                        amountText =
                            if (privacyMode) {
                                HIDDEN_AMOUNT
                            } else {
                                formatAmount(
                                    recipients.sumOf { it.amountSats },
                                    useSats,
                                    includeUnit = true,
                                )
                            },
                        amountSubtext =
                            reviewUsdSubtext(
                                recipients.sumOf { it.amountSats.toLong() },
                                btcPrice,
                                fiatCurrency,
                                privacyMode,
                            ),
                        destination =
                            pluralStringResource(
                                R.plurals.send_sending_recipients_format,
                                recipients.size,
                                recipients.size,
                            ),
                    )
                    return@ScrollableDialogSurface
                }

                // Sending To
                Text(
                    text = pluralStringResource(
                        R.plurals.send_sending_to_recipients_format,
                        recipients.size,
                        recipients.size,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(4.dp))

                // Recipient addresses (scrollable)
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                ) {
                    recipients.forEach { r ->
                        Text(
                            text = r.address,
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }

                // Label (if provided)
                if (!label.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loc_cf667fec),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccentTeal,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Divider
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BorderColor),
                )

                Spacer(modifier = Modifier.height(16.dp))

                DustSpendWarning(selectedUtxos = selectedUtxos)

                // Per-recipient amounts
                recipients.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.send_review_sending_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                        )
                        SendReviewValueColumn(
                            primaryText =
                                if (privacyMode) {
                                    HIDDEN_AMOUNT
                                } else {
                                    "-${formatAmount(
                                        r.amountSats,
                                        useSats,
                                    )} ${if (useSats) "sats" else "BTC"}"
                                },
                            color = AccentRed,
                            subtext = reviewUsdSubtext(r.amountSats.toLong(), btcPrice, fiatCurrency, privacyMode),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (reviewInputs.isNotEmpty()) {
                    SendReviewInputs(inputs = reviewInputs)
                    Spacer(modifier = Modifier.height(12.dp))
                }

                when {
                    isPreviewLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = BitcoinOrange,
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.loc_8ffa41a4),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    }
                    dryRunResult?.isError == true -> {
                        Text(
                            text = dryRunResult.error ?: "Transaction build failed",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentRed,
                        )
                    }
                    else -> {
                        if (hasChange && changeSats > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.loc_e09d7895),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = changeAddress?.let(::abbreviateReviewAddress) ?: "Wallet change",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = TextSecondary.copy(alpha = 0.7f),
                                    )
                                }
                                SendReviewValueColumn(
                                    primaryText =
                                        if (privacyMode) {
                                            HIDDEN_AMOUNT
                                        } else {
                                            "+${formatAmount(
                                                changeSats.toULong(),
                                                useSats,
                                            )} ${if (useSats) "sats" else "BTC"}"
                                        },
                                    color = SuccessGreen,
                                    subtext = reviewUsdSubtext(changeSats, btcPrice, fiatCurrency, privacyMode),
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.send_review_network_fee_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                                feeRateSubtitle?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary.copy(alpha = 0.7f),
                                    )
                                }
                            }
                            SendReviewValueColumn(
                                primaryText =
                                    if (privacyMode) {
                                        HIDDEN_AMOUNT
                                    } else {
                                        "-${formatAmount(
                                            feeSats.toULong(),
                                            useSats,
                                        )} ${if (useSats) "sats" else "BTC"}"
                                    },
                                color = BitcoinOrange,
                                subtext = reviewUsdSubtext(feeSats, btcPrice, fiatCurrency, privacyMode),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(BorderColor),
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.loc_03eece5a),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            SendReviewValueColumn(
                                primaryText =
                                    if (privacyMode) {
                                        HIDDEN_AMOUNT
                                    } else {
                                        "-${formatAmount(
                                            totalSats.toULong(),
                                            useSats,
                                        )} ${if (useSats) "sats" else "BTC"}"
                                    },
                                color = AccentRed,
                                subtext = reviewUsdSubtext(totalSats, btcPrice, fiatCurrency, privacyMode),
                                emphasize = true,
                            )
                        }

                        if (selectedUtxos != null && selectedUtxos.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text =
                                    pluralStringResource(
                                        R.plurals.loc_485306ed,
                                        selectedUtxos.size,
                                        selectedUtxos.size,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
    }

    if (showExportDialog) {
        TransactionExportDialog(
            format = TransactionExportFormat.PSBT,
            loadUnsigned = onLoadUnsigned,
            signedBase64 = signedBase64,
            accentColor = BitcoinOrange,
            onDismiss = { showExportDialog = false },
        )
    }
}

@Composable
internal fun MultiRecipientToggleChip(
    isMultiMode: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    available: Boolean = true,
) {
    val interactive = enabled && available
    Card(
        modifier =
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = interactive, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    when {
                        isMultiMode -> accentColor.copy(alpha = 0.15f)
                        available -> DarkSurface
                        else -> DarkSurface.copy(alpha = 0.6f)
                    },
            ),
        border =
            BorderStroke(
                1.dp,
                when {
                    isMultiMode -> accentColor
                    available -> BorderColor
                    else -> BorderColor.copy(alpha = 0.5f)
                },
            ),
    ) {
        if (isMultiMode) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.send_disable_multiple_recipients),
                tint = accentColor,
                modifier =
                    Modifier
                        .padding(IbisSpacing.RowCompact)
                        .size(16.dp),
            )
        } else {
            Text(
                text = stringResource(R.string.loc_fcc11f52),
                style = MaterialTheme.typography.labelMedium,
                color = if (available) TextSecondary else TextSecondary.copy(alpha = 0.5f),
                modifier = Modifier.padding(IbisSpacing.RowCompact),
            )
        }
    }
}

@Composable
internal fun RecipientsSummaryCard(
    modifier: Modifier = Modifier,
    accentColor: Color,
    borderColor: Color = BorderColor,
    addEnabled: Boolean = true,
    onAddRecipient: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(modifier),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            border = BorderStroke(1.dp, borderColor),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .padding(bottom = 20.dp),
                content = content,
            )
        }
        IconButton(
            onClick = onAddRecipient,
            enabled = addEnabled,
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.send_add_recipient),
                tint = if (addEnabled) accentColor else TextSecondary.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
