package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.window.DialogProperties
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.Layer2Provider
import github.aeonbtc.ibiswallet.data.model.SparkOnchainFeeQuote
import github.aeonbtc.ibiswallet.data.model.SparkOnchainFeeSpeed
import github.aeonbtc.ibiswallet.data.model.SparkSendState
import github.aeonbtc.ibiswallet.data.model.SparkToken
import github.aeonbtc.ibiswallet.data.model.SparkTokenBalance
import github.aeonbtc.ibiswallet.data.model.filterSparkTokenAmountInput
import github.aeonbtc.ibiswallet.data.model.formatSparkTokenAmount
import github.aeonbtc.ibiswallet.data.model.parseSparkTokenAmountToBaseUnits
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.nfc.NfcReaderUiState
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.AvailableBalanceMaxRow
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.NfcStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.QrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.RecipientAddressPreview
import github.aeonbtc.ibiswallet.ui.components.ReviewAmountRow
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.SendExternalOriginBanner
import github.aeonbtc.ibiswallet.ui.components.send.SendReceiptLine
import github.aeonbtc.ibiswallet.ui.components.send.SendProgressSection
import github.aeonbtc.ibiswallet.ui.components.send.SendStep
import github.aeonbtc.ibiswallet.ui.components.send.SendSuccessSection
import github.aeonbtc.ibiswallet.ui.components.send.SendStepState
import github.aeonbtc.ibiswallet.ui.components.send.SendSummary
import github.aeonbtc.ibiswallet.ui.components.send.abbreviateProgressTarget
import github.aeonbtc.ibiswallet.ui.components.ScrollableDialogSurface
import github.aeonbtc.ibiswallet.ui.components.ReviewDivider
import github.aeonbtc.ibiswallet.ui.theme.AccentRed
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.SparkPurple
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.WarningYellow
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.LightningKind
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import github.aeonbtc.ibiswallet.util.layer2RecipientValidationError
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel
import github.aeonbtc.ibiswallet.viewmodel.SendScreenDraft
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun SparkSendScreen(
    draft: SendScreenDraft,
    sendState: SparkSendState,
    denomination: String,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
    availableSats: Long,
    onUpdateDraft: (SendScreenDraft) -> Unit,
    onLoadOnchainFeeQuotes: suspend (String, Long, Boolean) -> List<SparkOnchainFeeQuote>,
    onPrepareSend: (String, Long?, SparkOnchainFeeSpeed, Boolean, String?) -> Unit,
    onPrepareSendMany: (List<Pair<String, Long>>, String?) -> Unit = { _, _ -> },
    onSendPrepared: () -> Unit,
    onSendPreparedMany: () -> Unit = {},
    onResetSend: () -> Unit,
    tokenBalances: List<SparkTokenBalance> = emptyList(),
    onPrepareTokenSend: ((String, String, java.math.BigInteger, Boolean, String?) -> Unit)? = null,
    externalOriginOrigin: WalletViewModel.PendingSendOrigin? = null,
    onClearExternalOriginNotice: () -> Unit = {},
    onPaymentComplete: () -> Unit = {},
) {
    // Seeded from the global denomination; amount-mode cycling stays local to this screen.
    var useSats by remember { mutableStateOf(denomination == SecureStorage.DENOMINATION_SATS) }
    var paymentRequest by remember { mutableStateOf(draft.recipientAddress) }
    var amountInput by remember { mutableStateOf(draft.amountInput) }
    var isUsdMode by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var showLabelField by remember { mutableStateOf(draft.label.isNotBlank()) }
    var labelText by remember { mutableStateOf(draft.label) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    // Fee captured at confirm time: the success state carries no fee, so the receipt needs it.
    var capturedFeeSats by remember { mutableStateOf<Long?>(null) }
    var prepareError by remember { mutableStateOf<String?>(null) }
    var onchainFeeSpeed by remember { mutableStateOf(SparkOnchainFeeSpeed.FAST) }
    var isMaxMode by remember { mutableStateOf(draft.isMaxSend) }
    var onchainFeeQuotes by remember { mutableStateOf<List<SparkOnchainFeeQuote>>(emptyList()) }
    var onchainFeeQuotesLoading by remember { mutableStateOf(false) }
    var isMultiMode by remember { mutableStateOf(false) }
    var showMultiDialog by remember { mutableStateOf(false) }
    // Synchronous review guard - sendState flips to Preparing only after the
    // ViewModel processes onPrepareSend, so a rapid double-tap would fire two
    // prepares (the second overwriting the first under sendMutex, then both
    // dialogs racing). Cleared whenever sendState settles below.
    var reviewClickGuard by remember { mutableStateOf(false) }
    val multiRecipients = remember { mutableStateListOf<Pair<String, String>>() }
    // Token mode (Liquid-USDt parity) - first held token only, toggled via the
    // "Send <ticker>" chip. Null = BTC.
    var selectedToken by remember { mutableStateOf<SparkToken?>(null) }
    val nonBtcTokens = remember(tokenBalances) { tokenBalances.filter { it.amount.signum() > 0 } }
    // If the token list loads after first composition, default to nothing
    // (BTC stays the default; the user opts into the token explicitly).
    LaunchedEffect(nonBtcTokens) {
        if (selectedToken != null && nonBtcTokens.none { it.token.tokenIdentifier == selectedToken?.tokenIdentifier }) {
            selectedToken = null
            amountInput = ""
            isMaxMode = false
        }
    }
    val isTokenMode = selectedToken != null
    val tokenBalance = selectedToken?.let { token -> tokenBalances.firstOrNull { it.token.tokenIdentifier == token.tokenIdentifier } }

    // NFC reader mode - tapping a tag fills the recipient via pendingSendInput.
    val sendNfcContext = LocalContext.current
    val mainActivity = sendNfcContext as? MainActivity
    val nfcReaderOwner = remember { Any() }
    val nfcAvailable = sendNfcContext.getNfcAvailability().canRead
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

    LaunchedEffect(draft) {
        if (showConfirmDialog) return@LaunchedEffect
        if (draft.recipientAddress.isNotBlank()) paymentRequest = draft.recipientAddress
        if (draft.amountInput.isNotBlank()) amountInput = draft.amountInput
        if (draft.label.isNotBlank()) {
            labelText = draft.label
            showLabelField = true
        }
        isMaxMode = draft.isMaxSend
    }

    LaunchedEffect(paymentRequest, amountInput, labelText, isMaxMode) {
        val updatedDraft = SendScreenDraft(
            recipientAddress = paymentRequest,
            amountInput = amountInput,
            label = labelText,
            isMaxSend = isMaxMode,
        )
        if (updatedDraft != draft) {
            onUpdateDraft(updatedDraft)
        }
    }

    val amountSats = remember(amountInput, denomination, isUsdMode, btcPrice, isTokenMode) {
        if (isTokenMode) null else parseSparkSendAmount(amountInput, useSats, isUsdMode, btcPrice)
    }
    val tokenAmountBaseUnits = remember(amountInput, selectedToken) {
        val token = selectedToken ?: return@remember null
        parseSparkTokenAmountToBaseUnits(amountInput, token.decimals)
    }
    val context = LocalContext.current
    val parsedRecipient = parseSendRecipient(paymentRequest.trim(), context)
    val tokenOnlyError =
        if (isTokenMode && paymentRequest.isNotBlank() && parsedRecipient !is ParsedSendRecipient.Spark) {
            stringResource(R.string.spark_send_token_spark_only)
        } else {
            null
        }
    val recipientValidationError = remember(parsedRecipient, paymentRequest, context, tokenOnlyError) {
        tokenOnlyError ?: if (paymentRequest.isBlank()) {
            null
        } else {
            layer2RecipientValidationError(parsedRecipient, Layer2Provider.SPARK, context = context)
        }
    }
    val recipientBadges = remember(parsedRecipient) { sparkRecipientModeBadges(parsedRecipient) }
    val busy =
        sendState is SparkSendState.Preparing ||
            sendState is SparkSendState.Sending ||
            sendState is SparkSendState.MultiSending

    fun parseMultiAmountToSats(raw: String): Long? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        return when {
            isUsdMode -> {
                val usd = t.toDoubleOrNull() ?: return null
                if (btcPrice == null || btcPrice <= 0) return null
                ((usd / btcPrice) * 100_000_000.0).roundToLong().takeIf { it > 0L }
            }
            useSats -> t.toLongOrNull()?.takeIf { it > 0L }
            else -> {
                val btc = t.toDoubleOrNull() ?: return null
                (btc * 100_000_000.0).roundToLong().takeIf { it > 0L }
            }
        }
    }

    val multiRecipientPairs =
        remember(multiRecipients.toList(), useSats, isUsdMode, btcPrice) {
            multiRecipients.mapNotNull { (addr, amt) ->
                val a = addr.trim()
                val sats = parseMultiAmountToSats(amt) ?: return@mapNotNull null
                if (a.isEmpty() || parseSendRecipient(a, context) !is ParsedSendRecipient.Spark) {
                    return@mapNotNull null
                }
                a to sats
            }
        }
    val multiTotalSats = multiRecipientPairs.sumOf { it.second }

    LaunchedEffect(amountInput, paymentRequest, isMaxMode, parsedRecipient, isMultiMode) {
        prepareError = null
    }

    LaunchedEffect(sendState) {
        when (sendState) {
            is SparkSendState.Preparing -> prepareError = null
            is SparkSendState.Error -> {
                reviewClickGuard = false
                // Keep confirm dialog open so failure is visible.
                if (!showConfirmDialog) {
                    prepareError = sendState.message
                }
            }
            is SparkSendState.Preview,
            is SparkSendState.MultiPreview,
            is SparkSendState.Sent,
            is SparkSendState.MultiSent,
            is SparkSendState.Idle,
            -> {
                reviewClickGuard = false
                prepareError = null
            }
            else -> Unit
        }
    }

    val recipientFixedAmountSats: Long? =
        when (parsedRecipient) {
            is ParsedSendRecipient.Bitcoin -> parsedRecipient.amountSats
            is ParsedSendRecipient.Spark -> parsedRecipient.amountSats
            is ParsedSendRecipient.Lightning -> parsedRecipient.amountSats
            else -> null
        }
    val hasUsableSendAmount =
        if (isTokenMode) {
            isMaxMode || (tokenAmountBaseUnits != null && tokenAmountBaseUnits.signum() > 0)
        } else {
            isMaxMode ||
                (amountSats != null && amountSats > 0L) ||
                (recipientFixedAmountSats != null && recipientFixedAmountSats > 0L)
        }
    val amountForSpendCheck: Long? =
        when {
            isTokenMode -> null
            isMaxMode -> null
            amountSats != null && amountSats > 0L -> amountSats
            recipientFixedAmountSats != null && recipientFixedAmountSats > 0L -> recipientFixedAmountSats
            else -> null
        }
    val selectedOnchainFeeSats =
        if (parsedRecipient is ParsedSendRecipient.Bitcoin) {
            onchainFeeQuotes.firstOrNull { it.speed == onchainFeeSpeed }?.feeSats ?: 0L
        } else {
            0L
        }
    val totalOutSats =
        when {
            isMaxMode -> availableSats
            amountForSpendCheck == null -> 0L
            parsedRecipient is ParsedSendRecipient.Bitcoin -> amountForSpendCheck + selectedOnchainFeeSats
            else -> amountForSpendCheck
        }
    val sparkClientOverBalance =
        if (isTokenMode) {
            val balance = tokenBalance?.amount
            !isMaxMode &&
                tokenAmountBaseUnits != null &&
                tokenAmountBaseUnits.signum() > 0 &&
                balance != null &&
                tokenAmountBaseUnits > balance
        } else {
            !isMaxMode &&
                amountForSpendCheck != null &&
                amountForSpendCheck > 0L &&
                totalOutSats > availableSats
        }
    val sparkAmountFieldError =
        prepareError?.takeIf { it.isNotBlank() }
            ?: if (sparkClientOverBalance) {
                stringResource(
                    R.string.balance_insufficient_funds_available_format,
                    formatAmount(availableSats.toULong(), useSats, includeUnit = false),
                    if (useSats) "sats" else "BTC",
                )
            } else {
                null
            }
    val canSparkReview =
        if (isTokenMode) {
            paymentRequest.isNotBlank() &&
                recipientValidationError == null &&
                !busy &&
                prepareError == null &&
                !sparkClientOverBalance &&
                hasUsableSendAmount &&
                onPrepareTokenSend != null
        } else if (isMultiMode) {
            multiRecipientPairs.size >= 2 &&
                multiTotalSats > 0L &&
                multiTotalSats <= availableSats &&
                !busy &&
                prepareError == null
        } else {
            paymentRequest.isNotBlank() &&
                recipientValidationError == null &&
                !busy &&
                prepareError == null &&
                !sparkClientOverBalance &&
                hasUsableSendAmount
        }

    LaunchedEffect(
        parsedRecipient,
        paymentRequest,
        amountSats,
        availableSats,
        isMaxMode,
        isMultiMode,
        recipientValidationError,
    ) {
        if (isMultiMode) {
            onchainFeeQuotesLoading = false
            onchainFeeQuotes = emptyList()
            return@LaunchedEffect
        }
        val quoteAmount =
            when {
                isMaxMode -> availableSats.takeIf { it > 0L }
                amountSats != null && amountSats > 0L -> amountSats
                else -> availableSats.takeIf { it > 0L }
            }
        if (parsedRecipient is ParsedSendRecipient.Bitcoin &&
            !isTokenMode &&
            quoteAmount != null &&
            recipientValidationError == null
        ) {
            // Debounce while typing; keep previous quotes visible until refresh completes.
            delay(350.milliseconds)
            onchainFeeQuotesLoading = true
            val quotes =
                runCatching {
                    onLoadOnchainFeeQuotes(paymentRequest.trim(), quoteAmount, isMaxMode)
                }.getOrNull()
            if (quotes != null) {
                onchainFeeQuotes = quotes
            }
            onchainFeeQuotesLoading = false
        } else {
            onchainFeeQuotesLoading = false
            onchainFeeQuotes = emptyList()
        }
    }

    fun clearSuccessfulSendDraft() {
        paymentRequest = ""
        amountInput = ""
        labelText = ""
        showLabelField = false
        isMaxMode = false
        isMultiMode = false
        multiRecipients.clear()
        onUpdateDraft(SendScreenDraft())
        onResetSend()
    }

    if (showMultiDialog) {
        val sparkOnlyError = stringResource(R.string.send_multi_spark_only)
        MultiRecipientDialog(
            recipients = multiRecipients,
            useSats = useSats,
            isUsdMode = isUsdMode,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            availableSats = availableSats,
            estimatedFeeSats = null,
            dryRunError = prepareError,
            validRecipientCount = multiRecipientPairs.size,
            totalSendingSats = multiTotalSats,
            accentColor = SparkPurple,
            addressValidator = { addr ->
                val p = parseSendRecipient(addr.trim(), context)
                when {
                    addr.isBlank() -> null
                    p is ParsedSendRecipient.Spark -> null
                    else -> sparkOnlyError
                }
            },
            parseScannedCode = { code ->
                when (val p = parseSendRecipient(code, context)) {
                    is ParsedSendRecipient.Spark -> p.paymentRequest to p.amountSats
                    else -> code to null
                }
            },
            sequentialNote = stringResource(R.string.send_multi_sequential_note),
            addressPlaceholder = stringResource(R.string.send_multi_spark_address_hint),
            onDone = { showMultiDialog = false },
            onDismiss = { showMultiDialog = false },
        )
    }

    if (showConfirmDialog) {
        SparkSendConfirmationDialog(
            sendState = sendState,
            useSats = useSats,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            summaryAmountText =
                amountSats
                    ?.takeIf { it > 0 }
                    ?.let { formatAmount(it.toULong(), useSats, includeUnit = true) },
            summaryDestination = paymentRequest.takeIf { it.isNotBlank() }?.let { abbreviateProgressTarget(it) },
            summaryFeeText =
                capturedFeeSats
                    ?.takeIf { it > 0 }
                    ?.let { formatAmount(it.toULong(), useSats, includeUnit = true) },
            summaryTotalText =
                amountSats?.let { amount ->
                    val fee = capturedFeeSats ?: 0L
                    formatAmount((amount + fee).coerceAtLeast(0L).toULong(), useSats, includeUnit = true)
                },
            summaryAmountFiatText =
                if (isTokenMode) {
                    null
                } else {
                    amountSats?.takeIf { it > 0 }?.let {
                        sparkReviewUsdSubtext(it, btcPrice, fiatCurrency, privacyMode)
                    }
                },
            summaryFeeFiatText =
                if (isTokenMode) {
                    null
                } else {
                    capturedFeeSats?.takeIf { it > 0 }?.let {
                        sparkReviewUsdSubtext(it, btcPrice, fiatCurrency, privacyMode)
                    }
                },
            summaryTotalFiatText =
                if (isTokenMode) {
                    null
                } else {
                    amountSats?.let { amount ->
                        sparkReviewUsdSubtext(
                            amount + (capturedFeeSats ?: 0L),
                            btcPrice,
                            fiatCurrency,
                            privacyMode,
                        )
                    }
                },
            onConfirm = {
                capturedFeeSats =
                    when (val current = sendState) {
                        is SparkSendState.Preview -> current.feeSats
                        is SparkSendState.MultiPreview -> current.totalFeeSats
                        else -> capturedFeeSats
                    }
                when (sendState) {
                    is SparkSendState.MultiPreview -> onSendPreparedMany()
                    else -> onSendPrepared()
                }
            },
            onDismiss = {
                val sendInFlight =
                    sendState is SparkSendState.Sending || sendState is SparkSendState.MultiSending
                if (!sendInFlight) {
                    showConfirmDialog = false
                }
                when (sendState) {
                    is SparkSendState.Sent,
                    is SparkSendState.MultiSent,
                    -> {
                        clearSuccessfulSendDraft()
                        onPaymentComplete()
                    }
                    is SparkSendState.Error -> {
                        prepareError = sendState.message
                        onResetSend()
                    }
                    is SparkSendState.Sending,
                    is SparkSendState.MultiSending,
                    -> Unit
                    else -> onResetSend()
                }
            },
            onDone = {
                showConfirmDialog = false
                clearSuccessfulSendDraft()
                onPaymentComplete()
            },
        )
    }

    if (showQrScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                showQrScanner = false
                val parsed = parseSendRecipient(code.trim(), context)
                val error = layer2RecipientValidationError(parsed, Layer2Provider.SPARK, context = context)
                if (error != null) {
                    scanError = error
                } else {
                    scanError = null
                    when (parsed) {
                        is ParsedSendRecipient.Bitcoin -> {
                            paymentRequest = parsed.address
                            amountInput = parsed.amountSats?.let { formatSparkSendAmountInput(it, useSats) }.orEmpty()
                            isMaxMode = false
                        }
                        is ParsedSendRecipient.Spark -> {
                            paymentRequest = parsed.paymentRequest
                            amountInput = parsed.amountSats?.let { formatSparkSendAmountInput(it, useSats) }.orEmpty()
                            isMaxMode = false
                        }
                        is ParsedSendRecipient.Lightning -> {
                            paymentRequest = parsed.paymentInput
                            amountInput = parsed.amountSats?.let { formatSparkSendAmountInput(it, useSats) }.orEmpty()
                            isMaxMode = false
                        }
                        else -> Unit
                    }
                }
            },
            onDismiss = { showQrScanner = false },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.loc_a274c658),
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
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
                                    SparkPurple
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
                    SparkChipButton(
                        text = stringResource(R.string.loc_002b1ce2),
                        selected = false,
                        enabled = false,
                        onClick = {},
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (externalOriginOrigin != null) {
                    SendExternalOriginBanner(origin = externalOriginOrigin)
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (nonBtcTokens.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.loc_cddf2d76),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val chipToken = nonBtcTokens.first().token
                        SparkChipButton(
                            text = if (isTokenMode) chipToken.ticker else "BTC",
                            selected = isTokenMode,
                            enabled = !busy,
                            onClick = {
                                selectedToken = if (isTokenMode) null else chipToken
                                amountInput = ""
                                isMaxMode = false
                                isMultiMode = false
                                isUsdMode = false
                                multiRecipients.clear()
                                onResetSend()
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.loc_eaf579ea), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    MultiRecipientToggleChip(
                        isMultiMode = isMultiMode,
                        enabled = !busy && !isTokenMode,
                        accentColor = SparkPurple,
                        onClick = {
                            if (!isMultiMode) {
                                isMultiMode = true
                                isMaxMode = false
                                multiRecipients.clear()
                                if (paymentRequest.isNotBlank() && amountInput.isNotBlank()) {
                                    multiRecipients.add(paymentRequest to amountInput)
                                }
                                multiRecipients.add("" to "")
                                if (multiRecipients.size < 2) multiRecipients.add("" to "")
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
                        modifier = Modifier.clickable(enabled = !busy) { showMultiDialog = true },
                        accentColor = SparkPurple,
                        borderColor = SparkPurple,
                        addEnabled = !busy,
                        onAddRecipient = {
                            multiRecipients.add("" to "")
                            showMultiDialog = true
                        },
                    ) {
                            Text(
                                text = stringResource(R.string.send_recipients_title_format, multiRecipientPairs.size),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.send_multi_sequential_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            if (multiTotalSats > 0L) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text =
                                        if (privacyMode) {
                                            "****"
                                        } else {
                                            formatAmount(multiTotalSats.toULong(), useSats, includeUnit = true)
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SparkPurple,
                                )
                            }
                    }
                } else {
                val onPaymentInput: (String) -> Unit =
                    onPaymentInput@{ input ->
                        onClearExternalOriginNotice()
                        val normalized = input.trim()
                        when (val parsed = parseSendRecipient(normalized, context)) {
                            is ParsedSendRecipient.Bitcoin -> {
                                paymentRequest = parsed.address
                                amountInput = parsed.amountSats?.let { formatSparkSendAmountInput(it, useSats) }.orEmpty()
                                isMaxMode = false
                            }
                            is ParsedSendRecipient.Spark -> {
                                paymentRequest = parsed.paymentRequest
                                amountInput = parsed.amountSats?.let { formatSparkSendAmountInput(it, useSats) }.orEmpty()
                                isMaxMode = false
                            }
                            is ParsedSendRecipient.Lightning -> {
                                paymentRequest = parsed.paymentInput
                                amountInput = parsed.amountSats?.let { formatSparkSendAmountInput(it, useSats) }.orEmpty()
                                isMaxMode = false
                            }
                            else -> {
                                paymentRequest = normalized
                                if (normalized.isEmpty()) amountInput = ""
                                isMaxMode = false
                            }
                        }
                    }
                IbisTextField(
                    value = paymentRequest,
                    onValueChange = onPaymentInput,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = stringResource(R.string.loc_ea3c0acf),
                            color = TextSecondary.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        ScanPasteIcons(
                            onScan = { showQrScanner = true },
                            onPaste = onPaymentInput,
                            tint = SparkPurple,
                            scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                        )
                    },
                    supportingText =
                        recipientValidationError?.let {
                            {
                                Text(
                                    text = it,
                                    color = ErrorRed,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        },
                    isError = recipientValidationError != null,
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = sparkTextFieldColors(),
                )
                val previewAddress =
                    when (parsedRecipient) {
                        is ParsedSendRecipient.Bitcoin -> parsedRecipient.address
                        is ParsedSendRecipient.Spark -> parsedRecipient.paymentRequest
                        is ParsedSendRecipient.Lightning ->
                            if (parsedRecipient.kind == LightningKind.BOLT11 ||
                                parsedRecipient.kind == LightningKind.BOLT12
                            ) {
                                parsedRecipient.paymentInput
                            } else {
                                null
                            }
                        else -> null
                    }
                if (previewAddress != null) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        recipientBadges.forEach { badge ->
                            SparkRecipientModeBadgeChip(label = badge.first, color = badge.second)
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            RecipientAddressPreview(address = previewAddress, topPadding = 0.dp)
                        }
                    }
                } else if (recipientBadges.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        recipientBadges.forEach { badge ->
                            SparkRecipientModeBadgeChip(label = badge.first, color = badge.second)
                        }
                    }
                }
                scanError?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isTokenMode) {
                        Text(
                            text =
                                stringResource(
                                    R.string.common_amount_ticker_format,
                                    selectedToken?.ticker.orEmpty(),
                                ),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                    } else {
                        AmountLabel(
                            useSats = useSats,
                            isUsdMode = isUsdMode,
                            fiatCurrency = fiatCurrency,
                        )
                    }
                    if (!isTokenMode) {
                        // Amount-mode cycle button: BTC -> Sats -> USD -> BTC
                        Card(
                            modifier = Modifier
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
                            colors = CardDefaults.cardColors(
                                containerColor = SparkPurple.copy(alpha = 0.15f),
                            ),
                            border = BorderStroke(1.dp, SparkPurple),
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
                                color = SparkPurple,
                                modifier = Modifier.padding(IbisSpacing.RowCompact),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                val conversionText =
                    if (isTokenMode) {
                        null
                    } else if (amountInput.isNotBlank() && amountSats != null && amountSats > 0 && btcPrice != null && btcPrice > 0) {
                        if (privacyMode) {
                            "≈ $SPARK_SEND_HIDDEN"
                        } else if (isUsdMode) {
                            "≈ ${formatAmount(amountSats.toULong(), useSats, includeUnit = true)}"
                        } else {
                            "≈ ${formatFiat((amountSats / 100_000_000.0) * btcPrice, fiatCurrency)}"
                        }
                    } else {
                        null
                    }

                IbisTextField(
                    value = amountInput,
                    onValueChange = { value ->
                        onClearExternalOriginNotice()
                        amountInput =
                            if (isTokenMode) {
                                filterSparkTokenAmountInput(value, selectedToken?.decimals ?: 6)
                            } else {
                                filterSparkAmountInput(value, useSats, isUsdMode)
                            }
                        isMaxMode = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = if (isTokenMode || isUsdMode) "0.00" else "0",
                            color = TextSecondary.copy(alpha = 0.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    suffix =
                        conversionText?.let {
                            {
                                Text(
                                    text = it,
                                    color = SparkPurple,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = sparkTextFieldColors(),
                    isError = sparkAmountFieldError != null,
                )

                if (sparkAmountFieldError != null && amountInput.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = sparkAmountFieldError,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningYellow,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                AvailableBalanceMaxRow(
                    amountText =
                        if (privacyMode) {
                            SPARK_SEND_HIDDEN
                        } else if (isTokenMode && tokenBalance != null) {
                            formatSparkTokenAmount(tokenBalance.amount, tokenBalance.token)
                        } else {
                            formatAmount(availableSats.toULong(), useSats, includeUnit = true)
                        },
                    fiatText =
                        if (isTokenMode) {
                            null
                        } else if (btcPrice != null && btcPrice > 0 && !privacyMode) {
                            val usdValue = (availableSats.toDouble() / 100_000_000.0) * btcPrice
                            " · ${formatFiat(usdValue, fiatCurrency)}"
                        } else {
                            null
                        },
                    accentColor = SparkPurple,
                    isMaxMode = isMaxMode,
                    maxEnabled = if (isTokenMode) (tokenBalance?.amount?.signum() ?: 0) > 0 && !busy else availableSats > 0 && !busy,
                    fadeWhenDisabled = true,
                    onMaxClick = {
                        if (isTokenMode && tokenBalance != null) {
                            amountInput = formatSparkTokenDisplayInput(tokenBalance.amount, tokenBalance.token)
                        } else {
                            amountInput = formatSparkSendAmountInput(availableSats, useSats)
                        }
                        isUsdMode = false
                        isMaxMode = true
                    },
                )
                } // end !isMultiMode amount section

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SparkChipButton(
                        text = stringResource(R.string.loc_cf667fec),
                        selected = showLabelField || labelText.isNotBlank(),
                        enabled = !busy,
                        onClick = { showLabelField = !showLabelField },
                    )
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
                            colors = sparkTextFieldColors(),
                        )
                    }
                }

                if (!isMultiMode && parsedRecipient is ParsedSendRecipient.Bitcoin) {
                    Spacer(modifier = Modifier.height(16.dp))
                    SparkOnchainFeeSpeedSection(
                        selectedSpeed = onchainFeeSpeed,
                        feeQuotes = onchainFeeQuotes,
                        isLoading = onchainFeeQuotesLoading,
                        privacyMode = privacyMode,
                        onSpeedSelected = { onchainFeeSpeed = it },
                        enabled = !busy,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        IbisPrimaryButton(
            onClick = {
                if (reviewClickGuard) return@IbisPrimaryButton
                reviewClickGuard = true
                showConfirmDialog = true
                val sendLabel = labelText.trim().takeIf { it.isNotBlank() }
                if (isTokenMode) {
                    val token = selectedToken
                    val prepare = onPrepareTokenSend
                    if (token != null && prepare != null) {
                        val amountForPrepare =
                            if (isMaxMode) {
                                tokenBalance?.amount?.takeIf { it.signum() > 0 }
                                    ?: tokenAmountBaseUnits?.takeIf { it.signum() > 0 }
                            } else {
                                tokenAmountBaseUnits?.takeIf { it.signum() > 0 }
                            }
                        if (amountForPrepare != null) {
                            prepare(
                                paymentRequest.trim(),
                                token.tokenIdentifier,
                                amountForPrepare,
                                isMaxMode,
                                sendLabel,
                            )
                        } else {
                            onResetSend()
                            showConfirmDialog = false
                            reviewClickGuard = false
                        }
                    }
                } else if (isMultiMode) {
                    onPrepareSendMany(multiRecipientPairs, sendLabel)
                } else {
                    val amountForPrepare: Long? =
                        when {
                            // Max-send ("drain") still needs an explicit amount
                            // everywhere except amount-bearing invoices - fixed
                            // invoice amount first, else the full balance (the
                            // repository re-resolves this defensively, but the
                            // screen owns the correct value).
                            isMaxMode ->
                                recipientFixedAmountSats?.takeIf { it > 0L }
                                    ?: availableSats.takeIf { it > 0L }
                            amountSats != null && amountSats > 0L -> amountSats
                            else -> recipientFixedAmountSats?.takeIf { it > 0L }
                        }
                    onPrepareSend(
                        paymentRequest.trim(),
                        amountForPrepare,
                        onchainFeeSpeed,
                        isMaxMode,
                        sendLabel,
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            enabled = canSparkReview && !reviewClickGuard,
            accentColor = SparkPurple,
        ) {
            Text(
                text = stringResource(R.string.loc_81f5c0cf),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SparkChipButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier =
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    when {
                        selected -> SparkPurple.copy(alpha = 0.15f)
                        enabled -> DarkSurface
                        else -> DarkSurface.copy(alpha = 0.6f)
                    },
            ),
        border = BorderStroke(1.dp, if (selected) SparkPurple else BorderColor.copy(alpha = if (enabled) 1f else 0.5f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color =
                when {
                    selected -> SparkPurple
                    enabled -> TextSecondary
                    else -> TextSecondary.copy(alpha = 0.5f)
                },
            modifier = Modifier.padding(IbisSpacing.RowCompact),
        )
    }
}

@Composable
private fun SparkRecipientModeBadgeChip(
    label: String,
    color: Color,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(color.copy(alpha = 0.14f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
        )
    }
}

@Composable
private fun SparkOnchainFeeSpeedSection(
    selectedSpeed: SparkOnchainFeeSpeed,
    feeQuotes: List<SparkOnchainFeeQuote>,
    isLoading: Boolean,
    privacyMode: Boolean,
    onSpeedSelected: (SparkOnchainFeeSpeed) -> Unit,
    enabled: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.loc_943c89b7),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
        ) {
            SparkFeeTargetButton(
                label = pluralStringResource(R.plurals.fee_estimate_approx_blocks, 1, 1),
                feeSats = feeQuotes.firstOrNull { it.speed == SparkOnchainFeeSpeed.FAST }?.feeSats,
                isSelected = selectedSpeed == SparkOnchainFeeSpeed.FAST,
                onClick = { onSpeedSelected(SparkOnchainFeeSpeed.FAST) },
                enabled = enabled,
                isLoading = isLoading,
                privacyMode = privacyMode,
                modifier = Modifier.weight(1f),
            )
            SparkFeeTargetButton(
                label = pluralStringResource(R.plurals.fee_estimate_approx_blocks, 3, 3),
                feeSats = feeQuotes.firstOrNull { it.speed == SparkOnchainFeeSpeed.MEDIUM }?.feeSats,
                isSelected = selectedSpeed == SparkOnchainFeeSpeed.MEDIUM,
                onClick = { onSpeedSelected(SparkOnchainFeeSpeed.MEDIUM) },
                enabled = enabled,
                isLoading = isLoading,
                privacyMode = privacyMode,
                modifier = Modifier.weight(1f),
            )
            SparkFeeTargetButton(
                label = pluralStringResource(R.plurals.fee_estimate_approx_blocks, 6, 6),
                feeSats = feeQuotes.firstOrNull { it.speed == SparkOnchainFeeSpeed.SLOW }?.feeSats,
                isSelected = selectedSpeed == SparkOnchainFeeSpeed.SLOW,
                onClick = { onSpeedSelected(SparkOnchainFeeSpeed.SLOW) },
                enabled = enabled,
                isLoading = isLoading,
                privacyMode = privacyMode,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SparkFeeTargetButton(
    label: String,
    feeSats: Long?,
    isSelected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    isLoading: Boolean,
    privacyMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = if (isSelected) SparkPurple.copy(alpha = 0.15f) else DarkSurface
    val borderColor = if (isSelected) SparkPurple else BorderColor
    val textColor = if (isSelected) SparkPurple else TextSecondary

    Card(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp, horizontal = 0.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (isSelected) MaterialTheme.colorScheme.onBackground else TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (isLoading && feeSats == null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = SparkPurple,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = feeSats?.let {
                        if (privacyMode) SPARK_SEND_HIDDEN else String.format(Locale.US, "%,d", it)
                    } ?: "-",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.loc_9384ed0d),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun sparkRecipientModeBadges(parsed: ParsedSendRecipient): List<Pair<String, Color>> =
    when (parsed) {
        is ParsedSendRecipient.Bitcoin -> listOf("Bitcoin" to BitcoinOrange)
        is ParsedSendRecipient.Lightning -> listOf("Lightning" to LightningYellow)
        is ParsedSendRecipient.Spark -> listOf("Spark" to SparkPurple)
        else -> emptyList()
    }

@Composable
private fun SparkSendConfirmationDialog(
    sendState: SparkSendState,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
    summaryAmountText: String? = null,
    summaryDestination: String? = null,
    summaryFeeText: String? = null,
    summaryTotalText: String? = null,
    summaryAmountFiatText: String? = null,
    summaryFeeFiatText: String? = null,
    summaryTotalFiatText: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    ScrollableDialogSurface(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = DarkSurface,
        actions = {
            when (sendState) {
                SparkSendState.Idle,
                SparkSendState.Preparing,
                -> {
                    IbisPrimaryButton(
                        onClick = { },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        enabled = false,
                        accentColor = SparkPurple,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = SparkPurple,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.loc_68504b99), style = MaterialTheme.typography.titleMedium)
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
                    ) {
                        Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                    }
                }
                is SparkSendState.Preview,
                is SparkSendState.MultiPreview,
                -> {
                    // Synchronous click guard - sendState flips to Sending only
                    // after the ViewModel processes the confirm, so a rapid
                    // double-tap would invoke onConfirm twice. The guard resets
                    // on every sendState change via the remember key.
                    var confirmGuard by remember(sendState) { mutableStateOf(false) }
                    IbisPrimaryButton(
                        onClick = {
                            if (!confirmGuard) {
                                confirmGuard = true
                                onConfirm()
                            }
                        },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        accentColor = SparkPurple,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.send_transaction), style = MaterialTheme.typography.titleMedium)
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
                    ) {
                        Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                    }
                }
                SparkSendState.Sending,
                is SparkSendState.MultiSending,
                -> {
                    IbisPrimaryButton(
                        onClick = { },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        enabled = false,
                        accentColor = SparkPurple,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = SparkPurple,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text =
                                if (sendState is SparkSendState.MultiSending) {
                                    stringResource(
                                        R.string.send_multi_progress_format,
                                        sendState.completed + 1,
                                        sendState.total,
                                    )
                                } else {
                                    stringResource(R.string.spark_send_status_submitting)
                                },
                            style = MaterialTheme.typography.titleMedium,
                        )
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
                        enabled = false,
                    ) {
                        Text(stringResource(R.string.loc_d2c0aec0), style = MaterialTheme.typography.titleMedium)
                    }
                }
                is SparkSendState.Error,
                is SparkSendState.Sent,
                is SparkSendState.MultiSent,
                -> {
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = BorderColor)
                    Spacer(modifier = Modifier.height(8.dp))
                    IbisButton(
                        onClick =
                            if (SendDialogPolicy.sparkCompletion(sendState) == SendDialogCompletion.Done) {
                                onDone
                            } else {
                                onDismiss
                            },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.loc_d2c0aec0), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
    ) {
        Text(
            text = stringResource(SendDialogPolicy.sparkTitleRes(sendState)),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(16.dp))
        when (sendState) {
            SparkSendState.Idle,
            SparkSendState.Preparing,
            -> Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = SparkPurple,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.loc_b86dbd12),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
            }
            is SparkSendState.Preview -> SparkSendReviewContent(
                preview = sendState,
                useSats = useSats,
                btcPrice = btcPrice,
                fiatCurrency = fiatCurrency,
                privacyMode = privacyMode,
            )
            is SparkSendState.MultiPreview -> {
                Text(
                    text = stringResource(R.string.send_multi_sequential_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                sendState.items.forEachIndexed { index, item ->
                    Text(
                        text = stringResource(R.string.send_recipient_number_format, index + 1),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                    Text(
                        text = if (privacyMode) "****" else item.paymentRequest,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            if (privacyMode) {
                                "****"
                            } else {
                                formatAmount(item.amountSats.toULong(), useSats, includeUnit = true)
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SparkPurple,
                    )
                    if (index < sendState.items.lastIndex) Spacer(modifier = Modifier.height(8.dp))
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text =
                        if (privacyMode) {
                            "****"
                        } else {
                            pluralStringResource(
                                R.plurals.send_sending_recipients_format,
                                sendState.items.size,
                                sendState.items.size,
                            ) +
                                " · " +
                                formatAmount(sendState.totalAmountSats.toULong(), useSats, includeUnit = true)
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
            }
            SparkSendState.Sending ->
                SparkSendProgressContent(
                    amountText = summaryAmountText,
                    amountSubtext = summaryAmountFiatText,
                    destination = summaryDestination,
                )
            is SparkSendState.MultiSending -> {
                Text(
                    text =
                        stringResource(
                            R.string.send_multi_progress_format,
                            sendState.completed + 1,
                            sendState.total,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = SparkPurple,
                    strokeWidth = 2.dp,
                )
            }
            is SparkSendState.Sent ->
                SendSuccessSection(
                    amountText = summaryAmountText,
                    accentColor = SparkPurple,
                    recipient = summaryDestination,
                    amountFiatText = summaryAmountFiatText,
                    lines =
                        buildList {
                            summaryFeeText?.let {
                                add(
                                    SendReceiptLine(
                                        label = stringResource(R.string.loc_f72cc482),
                                        value = it,
                                        valueColor = SparkPurple,
                                        valueSubtext = summaryFeeFiatText,
                                    ),
                                )
                            }
                            summaryTotalText?.let {
                                add(
                                    SendReceiptLine(
                                        label = stringResource(R.string.loc_03eece5a),
                                        value = it,
                                        emphasize = true,
                                        valueSubtext = summaryTotalFiatText,
                                    ),
                                )
                            }
                        },
                )
            is SparkSendState.MultiSent -> {
                Text(
                    text =
                        if (sendState.failed == 0) {
                            stringResource(R.string.send_multi_done_format, sendState.succeeded, sendState.succeeded)
                        } else {
                            stringResource(
                                R.string.send_multi_partial_format,
                                sendState.succeeded,
                                sendState.succeeded + sendState.failed,
                                sendState.failed,
                            )
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (sendState.failed == 0) SuccessGreen else WarningYellow,
                )
                sendState.detail?.takeIf { it.isNotBlank() }?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = it, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                }
            }
            is SparkSendState.Error -> {
                Text(
                    text = stringResource(R.string.ln_node_status_failed),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ErrorRed,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.ln_node_failure_reason),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text =
                        sendState.message.ifBlank {
                            stringResource(R.string.ln_node_status_failed)
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                )
            }
        }
    }
}

@Composable
private fun SparkSendProgressContent(
    amountText: String?,
    amountSubtext: String? = null,
    destination: String?,
) {
    amountText?.let {
        // Keep the amount and destination visible while the payment is in flight.
        SendSummary(
            amountText = it,
            amountSubtext = amountSubtext,
            accentColor = SparkPurple,
            destination = destination,
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
    SendProgressSection(
        message = stringResource(R.string.spark_send_status_message),
        accentColor = SparkPurple,
        steps =
            listOf(
                SendStep(
                    title = stringResource(R.string.spark_send_status_step_review_title),
                    detail = stringResource(R.string.spark_send_status_step_review_detail),
                    state = SendStepState.Complete,
                ),
                SendStep(
                    title = stringResource(R.string.spark_send_status_step_submit_title),
                    detail = stringResource(R.string.spark_send_status_step_submit_detail),
                    state = SendStepState.Active,
                ),
            ),
    )
}

@Composable
private fun SparkSendReviewContent(
    preview: SparkSendState.Preview?,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
) {
    if (preview == null) {
        Text(
            text = stringResource(R.string.loc_d91923f1),
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        return
    }

    Text(
        text = stringResource(R.string.loc_eaf579ea),
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = abbreviateSparkReviewText(preview.paymentRequest),
        style = MaterialTheme.typography.bodyLarge,
        fontFamily = FontFamily.Monospace,
        color = TextPrimary,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )

    Spacer(modifier = Modifier.height(16.dp))
    ReviewDivider()
    Spacer(modifier = Modifier.height(16.dp))

    val amountSats = preview.amountSats ?: 0L
    val feeSats = preview.feeSats ?: 0L
    if (preview.isToken) {
        val token =
            preview.tokenIdentifier?.let { id ->
                SparkToken.fromMetadata(
                    tokenIdentifier = id,
                    ticker = preview.tokenTicker ?: "",
                    name = preview.tokenTicker ?: "",
                    decimals = preview.tokenDecimals ?: 6,
                )
            }
        val tokenAmount = preview.tokenAmount?.let { runCatching { java.math.BigInteger(it) }.getOrNull() }
        val tokenFee = preview.tokenFee?.let { runCatching { java.math.BigInteger(it) }.getOrNull() }
        if (token != null && tokenAmount != null) {
            ReviewAmountRow(
                label = stringResource(R.string.send_review_sending_label),
                subtitle = abbreviateSparkReviewText(preview.paymentRequest, prefix = 8, suffix = 8),
                valueText = sparkReviewTokenText(tokenAmount, token, privacyMode),
                valueSubtext = null,
                color = AccentRed,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        if (token != null && tokenFee != null && tokenFee.signum() > 0) {
            ReviewAmountRow(
                label = sparkReviewFeeLabel(preview.method),
                subtitle = null,
                valueText = sparkReviewTokenText(tokenFee, token, privacyMode),
                valueSubtext = null,
                color = sparkReviewFeeColor(preview.method),
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        if (token != null && tokenAmount != null) {
            ReviewDivider()
            Spacer(modifier = Modifier.height(16.dp))
            val total = tokenAmount + (tokenFee ?: java.math.BigInteger.ZERO)
            ReviewAmountRow(
                label = stringResource(R.string.loc_03eece5a),
                valueText = sparkReviewTokenText(total, token, privacyMode),
                valueSubtext = null,
                color = AccentRed,
                bold = true,
            )
        }
        return
    }
    if (preview.amountSats != null) {
        ReviewAmountRow(
            label = stringResource(R.string.send_review_sending_label),
            subtitle = abbreviateSparkReviewText(preview.paymentRequest, prefix = 8, suffix = 8),
            valueText = sparkReviewAmountText(amountSats, useSats, privacyMode),
            valueSubtext = sparkReviewUsdSubtext(amountSats, btcPrice, fiatCurrency, privacyMode),
            color = AccentRed,
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (preview.feeSats != null) {
        ReviewAmountRow(
            label = sparkReviewFeeLabel(preview.method),
            subtitle = preview.onchainFeeSpeed?.displayName(),
            valueText = sparkReviewAmountText(feeSats, useSats, privacyMode),
            valueSubtext = sparkReviewUsdSubtext(feeSats, btcPrice, fiatCurrency, privacyMode),
            color = sparkReviewFeeColor(preview.method),
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    if (preview.amountSats != null || preview.feeSats != null) {
        ReviewDivider()
        Spacer(modifier = Modifier.height(16.dp))
        ReviewAmountRow(
            label = stringResource(R.string.loc_03eece5a),
            valueText = sparkReviewAmountText(amountSats + feeSats, useSats, privacyMode),
            valueSubtext = sparkReviewUsdSubtext(amountSats + feeSats, btcPrice, fiatCurrency, privacyMode),
            color = AccentRed,
            bold = true,
        )
    }
}

private fun sparkReviewTokenText(
    value: java.math.BigInteger,
    token: SparkToken,
    privacyMode: Boolean,
): String =
    if (privacyMode) {
        SPARK_SEND_HIDDEN
    } else {
        val formatted = formatSparkTokenAmount(value.abs(), token)
        if (value.signum() > 0) "-$formatted" else formatted
    }

private fun formatSparkTokenDisplayInput(
    amount: java.math.BigInteger,
    token: SparkToken,
): String {
    if (amount.signum() <= 0) return ""
    val decimals = token.decimals.coerceIn(0, 18)
    val divisor = java.math.BigDecimal.TEN.pow(decimals)
    return java.math.BigDecimal(amount)
        .divide(divisor, decimals, java.math.RoundingMode.DOWN)
        .stripTrailingZeros()
        .toPlainString()
}

private fun sparkReviewAmountText(
    value: Long,
    useSats: Boolean,
    privacyMode: Boolean,
): String =
    if (privacyMode) {
        SPARK_SEND_HIDDEN
    } else {
        // Zero is not a debit - never render "-0 sats".
        val formatted = formatAmount(value.coerceAtLeast(0L).toULong(), useSats, includeUnit = true)
        if (value > 0L) "-$formatted" else formatted
    }

private fun sparkReviewUsdSubtext(
    value: Long,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
): String? {
    if (privacyMode || btcPrice == null || btcPrice <= 0.0) return null
    return formatFiat((value.toDouble() / 100_000_000.0) * btcPrice, fiatCurrency)
}

@Composable
private fun sparkReviewFeeLabel(method: String): String =
    when {
        method.contains("Bitcoin", ignoreCase = true) -> stringResource(R.string.ark_review_fee_bitcoin)
        method.contains("Bolt", ignoreCase = true) || method.contains("Lightning", ignoreCase = true) ->
            stringResource(R.string.ark_review_fee_lightning)
        else -> stringResource(R.string.spark_review_fee_spark)
    }

private fun sparkReviewFeeColor(method: String): Color =
    when {
        method.contains("Bitcoin", ignoreCase = true) -> BitcoinOrange
        method.contains("Bolt", ignoreCase = true) || method.contains("Lightning", ignoreCase = true) -> LightningYellow
        else -> SparkPurple
    }

@Composable
private fun SparkOnchainFeeSpeed.displayName(): String =
    when (this) {
        SparkOnchainFeeSpeed.FAST -> stringResource(R.string.fee_speed_fast)
        SparkOnchainFeeSpeed.MEDIUM -> stringResource(R.string.fee_speed_medium)
        SparkOnchainFeeSpeed.SLOW -> stringResource(R.string.fee_speed_slow)
    }

private fun abbreviateSparkReviewText(
    value: String,
    prefix: Int = 12,
    suffix: Int = 8,
): String =
    if (value.length <= prefix + suffix + 3) {
        value
    } else {
        value.take(prefix) + "..." + value.takeLast(suffix)
    }

private fun filterSparkAmountInput(
    value: String,
    useSats: Boolean,
    isUsdMode: Boolean,
): String {
    // Do NOT strip commas - "0,5" would become "05" and parse as 5 BTC.
    // Commas simply fail the pattern, matching the Layer 1 / Liquid filters.
    var v = value
    val pattern =
        when {
            isUsdMode -> AmountInputPatterns.TWO_DECIMAL_REGEX
            useSats -> AmountInputPatterns.INTEGER_REGEX
            else -> AmountInputPatterns.EIGHT_DECIMAL_REGEX
        }
    while (v.isNotEmpty() && !v.matches(pattern)) {
        v = v.dropLast(1)
    }
    return v
}

private fun parseSparkSendAmount(
    input: String,
    useSats: Boolean,
    isUsdMode: Boolean,
    btcPrice: Double?,
): Long? {
    // No comma stripping - "0,5" must fail parsing, not become 5 BTC.
    val trimmed = input.trim()
    if (trimmed.isBlank()) return null
    return when {
        isUsdMode && btcPrice != null && btcPrice > 0 ->
            trimmed.toDoubleOrNull()?.let { ((it / btcPrice) * 100_000_000).roundToLong() }
        useSats -> trimmed.toLongOrNull()
        else -> trimmed.toDoubleOrNull()?.let { (it * 100_000_000).roundToLong() }
    }?.takeIf { it > 0 }
}

private fun formatSparkSendAmountInput(
    amountSats: Long,
    useSats: Boolean,
): String =
    if (useSats) {
        amountSats.toString()
    } else {
        String.format(Locale.US, "%.8f", amountSats / 100_000_000.0)
            .trimEnd('0')
            .trimEnd('.')
    }

private const val SPARK_SEND_HIDDEN = "****"
