
package github.aeonbtc.ibiswallet.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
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
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.SecureDialogSideEffect
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.Layer2Provider
import github.aeonbtc.ibiswallet.data.model.LiquidAsset
import github.aeonbtc.ibiswallet.data.model.LiquidInputInfo
import github.aeonbtc.ibiswallet.data.model.LiquidSendKind
import github.aeonbtc.ibiswallet.data.model.LiquidSendPreview
import github.aeonbtc.ibiswallet.data.model.LiquidSendState
import github.aeonbtc.ibiswallet.data.model.LiquidTransaction
import github.aeonbtc.ibiswallet.data.model.LiquidTxSource
import github.aeonbtc.ibiswallet.data.model.LiquidWalletState
import github.aeonbtc.ibiswallet.data.model.Recipient
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.nfc.NfcReaderUiState
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.AvailableBalanceMaxRow
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.NfcStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.QrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.RecipientAddressPreview
import github.aeonbtc.ibiswallet.ui.components.ReviewAmountRow
import github.aeonbtc.ibiswallet.ui.components.ReviewTransactionHeader
import github.aeonbtc.ibiswallet.ui.components.SignTransactionRow
import github.aeonbtc.ibiswallet.ui.components.TransactionExportDialog
import github.aeonbtc.ibiswallet.ui.components.TransactionExportFormat
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.SendExternalOriginBanner
import github.aeonbtc.ibiswallet.ui.components.ScrollableDialogSurface
import github.aeonbtc.ibiswallet.ui.components.formatFeeRate
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.components.send.ReviewInputLine
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewInputsHeader
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewInputsList
import github.aeonbtc.ibiswallet.ui.components.send.SendReceiptLine
import github.aeonbtc.ibiswallet.ui.components.send.SendProgressSection
import github.aeonbtc.ibiswallet.ui.components.send.SendStep
import github.aeonbtc.ibiswallet.ui.components.send.SendSuccessSection
import github.aeonbtc.ibiswallet.ui.components.send.SendStepState
import github.aeonbtc.ibiswallet.ui.components.send.SendSummary
import github.aeonbtc.ibiswallet.ui.components.ReviewDivider
import github.aeonbtc.ibiswallet.ui.theme.AccentRed
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.LiquidTeal
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TextTertiary
import github.aeonbtc.ibiswallet.ui.theme.WarningYellow
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import github.aeonbtc.ibiswallet.util.layer2RecipientValidationError
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel
import github.aeonbtc.ibiswallet.viewmodel.SendScreenDraft
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

@Composable
fun LiquidSendScreen(
    denomination: String = SecureStorage.DENOMINATION_BTC,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    isLiquidWatchOnly: Boolean = false,
    liquidState: LiquidWalletState = LiquidWalletState(),
    liquidUtxos: List<UtxoInfo> = emptyList(),
    spendUnconfirmed: Boolean = true,
    requireCoinControl: Boolean = false,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    draft: SendScreenDraft = SendScreenDraft(),
    liquidSendState: LiquidSendState = LiquidSendState.Idle,
    onUpdateDraft: (SendScreenDraft) -> Unit = {},
    onPreviewLiquidSend: (
        address: String,
        amountSats: Long,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        isMaxSend: Boolean,
        label: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onPreviewLiquidSendMulti: (
        recipients: List<Recipient>,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
    ) -> Unit = { _, _, _, _ -> },
    onSignLiquidSend: () -> Unit = {},
    onBroadcastSignedLiquidSend: () -> Unit = {},
    onClearSignedLiquidSend: () -> Unit = {},
    onCreatePset: (
        address: String,
        amountSats: Long,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        isMaxSend: Boolean,
        label: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onPreviewAssetSend: (
        address: String,
        amount: Long,
        assetId: String,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onCreateAssetPset: (
        address: String,
        amount: Long,
        assetId: String,
        feeRate: Double,
        selectedUtxos: List<UtxoInfo>?,
        label: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    preSelectedUtxo: UtxoInfo? = null,
    onClearPreSelectedUtxo: () -> Unit = {},
    onClearDraft: () -> Unit = {},
    onResetSend: () -> Unit = {},
    externalOriginOrigin: WalletViewModel.PendingSendOrigin? = null,
    onClearExternalOriginNotice: () -> Unit = {},
    onPaymentComplete: () -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var recipientAddress by remember { mutableStateOf(draft.recipientAddress) }
    var amountInput by remember { mutableStateOf(draft.amountInput) }
    var feeRate by remember { mutableDoubleStateOf(resolveLiquidDraftFeeRate(draft)) }
    var feeRateInput by remember { mutableStateOf(formatFeeRate(resolveLiquidDraftFeeRate(draft))) }
    var isUsdMode by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var dismissedSendError by remember { mutableStateOf<String?>(null) }
    var wasSending by remember { mutableStateOf(false) }
    var showCoinControl by remember { mutableStateOf(false) }
    val selectedUtxos = remember {
        mutableStateListOf<UtxoInfo>().also { list ->
            if (preSelectedUtxo != null) list.add(preSelectedUtxo)
        }
    }

    var selectedSendAsset by remember {
        val fromPreSelected = preSelectedUtxo?.assetId
            ?.takeIf { !LiquidAsset.isPolicyAsset(it) }
            ?.let { LiquidAsset.resolve(it) }
        val fromDraft = draft.assetId
            ?.takeIf { !LiquidAsset.isPolicyAsset(it) }
            ?.let { LiquidAsset.resolve(it) }
        mutableStateOf(fromPreSelected ?: fromDraft)
    }

    LaunchedEffect(preSelectedUtxo) {
        if (preSelectedUtxo != null) {
            selectedUtxos.clear()
            selectedUtxos.add(preSelectedUtxo)
            val assetId = preSelectedUtxo.assetId
            selectedSendAsset = if (assetId != null && !LiquidAsset.isPolicyAsset(assetId)) LiquidAsset.resolve(assetId) else null
            onClearPreSelectedUtxo()
        }
    }
    var isMultiMode by remember { mutableStateOf(false) }
    var showMultiDialog by remember { mutableStateOf(false) }
    val multiRecipients = remember { mutableStateListOf<Pair<String, String>>() }
    var isMaxMode by remember { mutableStateOf(draft.isMaxSend) }
    var showLabelField by remember { mutableStateOf(draft.label.isNotEmpty()) }
    var labelText by remember { mutableStateOf(draft.label) }

    fun clearLocalSendForm() {
        recipientAddress = ""
        amountInput = ""
        feeRate = MIN_LIQUID_FEE_RATE
        feeRateInput = formatFeeRate(MIN_LIQUID_FEE_RATE)
        isUsdMode = false
        showQrScanner = false
        dismissedSendError = null
        showCoinControl = false
        selectedUtxos.clear()
        selectedSendAsset = null
        isMultiMode = false
        showMultiDialog = false
        multiRecipients.clear()
        isMaxMode = false
        showLabelField = false
        labelText = ""
    }

    // Seeded from the global denomination; amount-mode cycling stays local to this screen.
    var useSats by remember { mutableStateOf(denomination == SecureStorage.DENOMINATION_SATS) }
    val sendAsset: LiquidAsset? = selectedSendAsset
    val isAssetMode = sendAsset != null
    val parsedRecipient = remember(recipientAddress, context) { parseSendRecipient(recipientAddress, context) }
    val liquidRecipient = parsedRecipient as? ParsedSendRecipient.Liquid
    val isMultiAvailable = !isLiquidWatchOnly
    val isMaxAvailable = true
    val isUsdAmountModeAvailable = !isAssetMode
    val recipientModeBadges = remember(parsedRecipient) {
        buildRecipientModeBadges(parsedRecipient)
    }
    val addressValidationError = remember(parsedRecipient, isMultiMode, isAssetMode, resources) {
        if (isMultiMode) {
            null
        } else if (isAssetMode && parsedRecipient is ParsedSendRecipient.Lightning) {
            resources.getString(R.string.liquid_lightning_unavailable_format, sendAsset.ticker)
        } else {
            layer2RecipientValidationError(parsedRecipient, Layer2Provider.LIQUID, context = context)
        }
    }
    val isAddressValid = recipientAddress.isNotBlank() && addressValidationError == null
    val allSpendableUtxos = remember(liquidUtxos) { liquidUtxos.filter { !it.isFrozen } }
    val spendableUtxos = remember(allSpendableUtxos, sendAsset) {
        if (sendAsset != null) {
            allSpendableUtxos.filter { it.assetId == sendAsset.assetId }
        } else {
            allSpendableUtxos.filter { utxo ->
                val assetId = utxo.assetId
                assetId == null || LiquidAsset.isPolicyAsset(assetId)
            }
        }
    }
    val selectedUtxoSnapshot = selectedUtxos.toList()
    // Available to spend - selected coin-control UTXOs, else unfrozen UTXOs for the
    // send asset (Balance still shows full wallet totals including frozen).
    val availableSats =
        remember(selectedUtxoSnapshot, spendableUtxos, liquidState.balanceSats, liquidState.assetBalances, sendAsset) {
            if (selectedUtxoSnapshot.isNotEmpty()) {
                selectedUtxoSnapshot.sumOf { it.amountSats.toLong() }
            } else {
                spendableUtxos.sumOf { it.amountSats.toLong() }
            }
        }
    val coinControlAsset =
        remember(selectedUtxoSnapshot) {
            if (selectedUtxoSnapshot.isEmpty()) null
            else {
                val nonLbtc = selectedUtxoSnapshot.filter { u ->
                    val assetId = u.assetId
                    assetId != null && !LiquidAsset.isPolicyAsset(assetId)
                }
                nonLbtc.firstOrNull()?.assetId?.let { LiquidAsset.resolve(it) }
            }
        }
    val amountSats = if (isAssetMode) {
        parseAssetAmountToBaseUnits(amountInput, sendAsset)
    } else {
        parseLiquidAmountInputToSats(amountInput, useSats, isUsdMode, btcPrice)
    }
    val multiRecipientList =
        remember(multiRecipients.toList(), useSats, isUsdMode, btcPrice) {
            multiRecipients.mapNotNull { (addressInput, amountInputValue) ->
                val parsed = parseSendRecipient(addressInput.trim(), context)
                if (parsed !is ParsedSendRecipient.Liquid) {
                    return@mapNotNull null
                }
                val sats = parseLiquidAmountInputToSats(amountInputValue, useSats, isUsdMode, btcPrice)
                if (sats <= 0L) {
                    return@mapNotNull null
                }
                Recipient(parsed.address, sats.toULong())
            }
        }
    val multiTotalSats = multiRecipientList.sumOf { it.amountSats.toLong() }
    val txLabel = labelText.trim().takeIf { showLabelField && it.isNotBlank() }
    val preview = currentLiquidSendPreview(liquidSendState)
    val inlineSendError = if (!showConfirmDialog) dismissedSendError else null
    val sendingState = liquidSendState as? LiquidSendState.Sending
    val isSendLocked = sendingState != null
    val chainSendPreviewReady = liquidSendState is LiquidSendState.ReviewReady
    val assetOverBalance =
        isAssetMode &&
            liquidRecipient != null &&
            isAddressValid &&
            !isMaxMode &&
            amountSats > 0L &&
            amountSats > availableSats
    val multiLbtcOverAvailable =
        isMultiMode &&
            !isAssetMode &&
            multiRecipientList.size >= 2 &&
            multiTotalSats > availableSats
    val assetOverBalanceMessage =
        if (assetOverBalance) {
            stringResource(
                R.string.balance_insufficient_funds_available_format,
                formatLiquidAmount(availableSats, useSats),
                if (useSats) "sats" else "BTC",
            )
        } else {
            null
        }
    val multiOverBalanceMessage =
        if (multiLbtcOverAvailable) {
            stringResource(
                R.string.balance_insufficient_funds_available_format,
                formatLiquidAmount(availableSats, useSats),
                if (useSats) "sats" else "BTC",
            )
        } else {
            null
        }
    val amountFieldInlineError = inlineSendError ?: assetOverBalanceMessage
    val previewErrorForMulti = inlineSendError ?: multiOverBalanceMessage
    // Jade firmware does not support QR PSET signing yet. Keep the PSET export /
    // import / broadcast stack ready, but block the Send-screen entry until it does.
    val canReview =
        liquidState.isInitialized &&
            !isLiquidWatchOnly &&
            !isSendLocked &&
            when {
                isMultiMode ->
                    multiRecipientList.size >= 2 &&
                        chainSendPreviewReady &&
                        !multiLbtcOverAvailable
                liquidRecipient != null ->
                    isAddressValid &&
                        (amountSats > 0L || isMaxMode) &&
                        !assetOverBalance &&
                        chainSendPreviewReady
                else -> false
            }

    LaunchedEffect(draft.selectedUtxoOutpoints, spendableUtxos) {
        if (draft.selectedUtxoOutpoints.isNotEmpty() && selectedUtxos.isEmpty()) {
            val restored = selectCoinControlUtxos(draft.selectedUtxoOutpoints, spendableUtxos)
            selectedUtxos.addAll(restored)
        }
    }

    LaunchedEffect(spendableUtxos) {
        reconcileCoinControlSelection(selectedUtxos, spendableUtxos)
    }

    LaunchedEffect(draft) {
        if (showConfirmDialog) return@LaunchedEffect
        val draftWasCleared =
            draft.recipientAddress.isEmpty() &&
                draft.amountInput.isEmpty() &&
                draft.label.isEmpty() &&
                recipientAddress.isNotEmpty() &&
                draft.assetId == null &&
                draft.selectedUtxoOutpoints.isEmpty()
        if (draftWasCleared) {
            recipientAddress = ""
            amountInput = ""
            feeRate = MIN_LIQUID_FEE_RATE
            feeRateInput = formatFeeRate(MIN_LIQUID_FEE_RATE)
            isUsdMode = false
            isMaxMode = false
            showLabelField = false
            labelText = ""
            selectedUtxos.clear()
        } else if (draft.recipientAddress.isNotEmpty() && draft.recipientAddress != recipientAddress) {
            recipientAddress = draft.recipientAddress
            amountInput = draft.amountInput
            feeRate = resolveLiquidDraftFeeRate(draft)
            feeRateInput = formatFeeRate(feeRate)
            isMaxMode = draft.isMaxSend
            if (draft.label.isNotBlank()) {
                labelText = draft.label
                showLabelField = true
            }
            onUpdateDraft(SendScreenDraft())
        }
        val draftAssetId = draft.assetId
        if (draftAssetId != null && !LiquidAsset.isPolicyAsset(draftAssetId)) {
            selectedSendAsset = LiquidAsset.resolve(draftAssetId)
        }
    }

    LaunchedEffect(recipientAddress, amountInput, labelText, feeRate, isMaxMode, selectedUtxoSnapshot, sendAsset) {
        onUpdateDraft(
            SendScreenDraft(
                recipientAddress = recipientAddress,
                amountInput = amountInput,
                label = labelText,
                feeRate = feeRate,
                isMaxSend = isMaxMode,
                selectedUtxoOutpoints = selectedUtxoSnapshot.map { it.outpoint },
                assetId = sendAsset?.assetId,
            ),
        )
    }
    LaunchedEffect(liquidSendState, showConfirmDialog) {
        val isSendingNow = liquidSendState is LiquidSendState.Sending
        var handledPostSendTransition = false
        if (wasSending && !isSendingNow) {
            handledPostSendTransition = true
            when (liquidSendState) {
                is LiquidSendState.Failed -> {
                    dismissedSendError = null
                    clearLocalSendForm()
                    onClearDraft()
                    showConfirmDialog = true
                }
                is LiquidSendState.Success -> {
                    // Keep the dialog open so the user actually sees the confirmation.
                    dismissedSendError = null
                    clearLocalSendForm()
                    onClearDraft()
                }
                is LiquidSendState.Estimating -> Unit
                else -> Unit
            }
        }
        if (!handledPostSendTransition) {
            when (val state = liquidSendState) {
                is LiquidSendState.ReviewReady -> dismissedSendError = null
                is LiquidSendState.Failed ->
                    if (!showConfirmDialog) {
                        dismissedSendError = state.error
                    }
                is LiquidSendState.Estimating ->
                    if (!showConfirmDialog) {
                        dismissedSendError = null
                    }
                else -> Unit
            }
        }
        wasSending = isSendingNow
    }

    LaunchedEffect(liquidSendState, isMaxMode, isMultiMode, isUsdMode, useSats, btcPrice, isAssetMode) {
        if (!isMaxMode || isMultiMode) return@LaunchedEffect
        val maxPreview = liquidSendState as? LiquidSendState.ReviewReady ?: return@LaunchedEffect
        val maxAmount = maxPreview.preview.totalRecipientSats ?: return@LaunchedEffect
        amountInput = if (isAssetMode) {
            val divisor = 10.0.pow(sendAsset.precision.toDouble())
            val full = String.format(Locale.US, "%.${sendAsset.precision}f", maxAmount.toDouble() / divisor)
            full.trimEnd('0').trimEnd('.')
        } else {
            formatLiquidInputAmount(maxAmount, useSats, isUsdMode, btcPrice)
        }
    }

    LaunchedEffect(
        recipientAddress,
        amountSats,
        feeRate,
        selectedUtxoSnapshot,
        isMaxMode,
        labelText,
        showLabelField,
        isMultiMode,
        liquidState.isInitialized,
    ) {
        if (isMultiMode || isSendLocked || showConfirmDialog) return@LaunchedEffect
        if (!liquidState.isInitialized) {
            onResetSend()
            return@LaunchedEffect
        }
        delay(150.milliseconds)
        val effectiveAssetId = (parsedRecipient as? ParsedSendRecipient.Liquid)?.assetId ?: draft.assetId
        val isAssetSend = effectiveAssetId != null && !LiquidAsset.isPolicyAsset(effectiveAssetId)
        when (parsedRecipient) {
            is ParsedSendRecipient.Liquid -> {
                if (isAddressValid && (amountSats > 0L || isMaxMode)) {
                    if (isAssetSend) {
                        onPreviewAssetSend(
                            parsedRecipient.address,
                            amountSats,
                            effectiveAssetId,
                            feeRate,
                            selectedUtxoSnapshot.ifEmpty { null },
                            txLabel,
                        )
                    } else {
                        onPreviewLiquidSend(
                            parsedRecipient.address,
                            amountSats,
                            feeRate,
                            selectedUtxoSnapshot.ifEmpty { null },
                            isMaxMode,
                            txLabel,
                        )
                    }
                } else {
                    onResetSend()
                }
            }

            else -> onResetSend()
        }
    }

    LaunchedEffect(
        multiRecipientList,
        feeRate,
        selectedUtxoSnapshot,
        labelText,
        showLabelField,
        isMultiMode,
        liquidState.isInitialized,
        showConfirmDialog,
    ) {
        if (!isMultiMode || isSendLocked || showConfirmDialog) return@LaunchedEffect
        if (!liquidState.isInitialized) {
            onResetSend()
            return@LaunchedEffect
        }
        delay(150.milliseconds)
        if (multiRecipientList.size >= 2) {
            onPreviewLiquidSendMulti(
                multiRecipientList,
                feeRate,
                selectedUtxoSnapshot.ifEmpty { null },
                txLabel,
            )
        } else {
            onResetSend()
        }
    }

    val mainActivity = context as? MainActivity
    val nfcReaderOwner = remember { Any() }
    val isPreview = LocalInspectionMode.current
    val nfcAvailable = !isPreview && context.getNfcAvailability().canRead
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

    if (showCoinControl) {
        LiquidCoinControlDialog(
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
                selectedUtxos.addAll(
                    if (spendUnconfirmed) {
                        spendableUtxos
                    } else {
                        spendableUtxos.filter { it.isConfirmed }
                    },
                )
            },
            onClearAll = { selectedUtxos.clear() },
            onDismiss = { showCoinControl = false },
        )
    }

    if (showMultiDialog) {
        LiquidMultiRecipientDialog(
            recipients = multiRecipients,
            useSats = useSats,
            isUsdMode = isUsdMode,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            availableSats = availableSats,
            coinControlAsset = coinControlAsset,
            selectedUtxoCount = selectedUtxoSnapshot.size,
            estimatedFeeSats = preview?.feeSats,
            validRecipientCount = multiRecipientList.size,
            totalSendingSats = multiTotalSats,
            previewError = previewErrorForMulti,
            onDone = { showMultiDialog = false },
            onDismiss = { showMultiDialog = false },
        )
    }

    if (showQrScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                val parsedScan = parseSendRecipient(code.trim(), context)
                val scanError = layer2RecipientValidationError(parsedScan, Layer2Provider.LIQUID, context = context)
                if (scanError != null) {
                    dismissedSendError = scanError
                } else {
                    when (parsedScan) {
                        is ParsedSendRecipient.Liquid -> {
                            recipientAddress = parsedScan.address
                            amountInput = parsedScan.amountSats?.let { formatLiquidInputAmount(it, useSats, isUsdMode, btcPrice) }.orEmpty()
                            parsedScan.label?.let {
                                labelText = it
                                showLabelField = true
                            }
                            isMaxMode = false
                        }

                        else -> Unit
                    }
                }
                showQrScanner = false
            },
            onDismiss = { showQrScanner = false },
        )
    }

    val shouldShowSendDialog =
        showConfirmDialog &&
            when (liquidSendState) {
                is LiquidSendState.Estimating,
                is LiquidSendState.ReviewReady,
                is LiquidSendState.Signing,
                is LiquidSendState.Signed,
                is LiquidSendState.Sending,
                is LiquidSendState.Failed,
                -> true
                is LiquidSendState.Success,
                LiquidSendState.Idle,
                -> false
            }

    if (shouldShowSendDialog) {
        val confirmAddress = liquidRecipient?.address ?: recipientAddress.trim()
        val confirmAmountSats = amountSats
        val confirmFeeRate = feeRate
        val confirmIsMaxMode = isMaxMode
        val confirmAssetId = (parsedRecipient as? ParsedSendRecipient.Liquid)?.assetId ?: draft.assetId
        val confirmIsAssetSend = confirmAssetId != null && !LiquidAsset.isPolicyAsset(confirmAssetId)
        LiquidSendConfirmationDialog(
            sendState = liquidSendState,
            isLiquidWatchOnly = isLiquidWatchOnly,
            useSats = useSats,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            onSign = onSignLiquidSend,
            onUnsign = onClearSignedLiquidSend,
            signedBase64 = (liquidSendState as? LiquidSendState.Signed)?.prepared?.finalizedPsetBase64,
            onLoadUnsigned = { currentLiquidSendPreview(liquidSendState)?.unsignedPsetBase64 },
            onConfirm = {
                if (isLiquidWatchOnly) {
                    if (confirmIsAssetSend) {
                        showConfirmDialog = false
                        onCreateAssetPset(
                            confirmAddress,
                            confirmAmountSats,
                            confirmAssetId,
                            confirmFeeRate,
                            selectedUtxoSnapshot.ifEmpty { null },
                            txLabel,
                        )
                    } else {
                        showConfirmDialog = false
                        onCreatePset(
                            confirmAddress,
                            confirmAmountSats,
                            confirmFeeRate,
                            selectedUtxoSnapshot.ifEmpty { null },
                            confirmIsMaxMode,
                            txLabel,
                        )
                    }
                } else {
                    onBroadcastSignedLiquidSend()
                }
            },
            onDismiss = {
                when (liquidSendState) {
                    is LiquidSendState.Estimating,
                    is LiquidSendState.ReviewReady -> {
                        showConfirmDialog = false
                    }
                    is LiquidSendState.Signing -> Unit
                    is LiquidSendState.Signed -> {
                        onClearSignedLiquidSend()
                        showConfirmDialog = false
                    }
                    is LiquidSendState.Sending -> {
                        if (liquidSendState.canDismiss) {
                            showConfirmDialog = false
                        }
                    }
                    is LiquidSendState.Success,
                    is LiquidSendState.Failed,
                    -> {
                        showConfirmDialog = false
                        onResetSend()
                        if (liquidSendState is LiquidSendState.Success) {
                            onPaymentComplete()
                        }
                    }
                    LiquidSendState.Idle -> {
                        showConfirmDialog = false
                    }
                }
            },
        )
    }

    val pendingLiquidTxs = remember(liquidState.transactions) {
        liquidState.transactions.filter { tx ->
            tx.height == null && tx.balanceSatoshi < 0 && tx.source == LiquidTxSource.NATIVE
        }
    }
    val hasPendingPayments = pendingLiquidTxs.isNotEmpty()
    val pendingCount = pendingLiquidTxs.size
    var pendingCardExpanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (hasPendingPayments) {
            PendingPaymentsCard(
                pendingLiquidTxs = pendingLiquidTxs,
                pendingCount = pendingCount,
                expanded = pendingCardExpanded,
                onExpandedChange = { pendingCardExpanded = it },
                privacyMode = privacyMode,
                useSats = useSats,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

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
                        val nonLbtcAssets = liquidState.assetBalances.filter { !it.asset.isPolicyAsset }
                        if (nonLbtcAssets.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.loc_cddf2d76),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary,
                                )
                                val currentLabel = if (isAssetMode) sendAsset.ticker else "L-BTC"
                                Card(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            selectedSendAsset = if (isAssetMode) null else nonLbtcAssets.first().asset
                                            selectedUtxos.clear()
                                            amountInput = ""
                                            isMaxMode = false
                                            isUsdMode = false
                                            isMultiMode = false
                                        },
                                    shape = RoundedCornerShape(6.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = LiquidTeal.copy(alpha = 0.15f),
                                    ),
                                    border = BorderStroke(1.dp, LiquidTeal),
                                ) {
                                    Text(
                                        text = currentLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LiquidTeal,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.loc_972e5de0),
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                        }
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

                    val hasUtxos = spendableUtxos.isNotEmpty()
                    val coinControlActive = selectedUtxos.isNotEmpty()
                    Card(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = liquidState.isInitialized && hasUtxos) { showCoinControl = true },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = if (coinControlActive) LiquidTeal.copy(alpha = 0.15f) else DarkSurface),
                        border = BorderStroke(1.dp, if (coinControlActive) LiquidTeal else BorderColor),
                    ) {
                        Text(
                            text =
                                if (coinControlActive) {
                                    "${stringResource(R.string.send_utxos_selected_prefix)} (${selectedUtxos.size})"
                                } else {
                                    stringResource(R.string.loc_47914d64)
                                },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (coinControlActive) LiquidTeal else TextSecondary,
                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (externalOriginOrigin != null) {
                    SendExternalOriginBanner(origin = externalOriginOrigin)
                    Spacer(modifier = Modifier.height(12.dp))
                }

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
                        enabled = liquidState.isInitialized,
                        available = isMultiAvailable,
                        accentColor = LiquidTeal,
                        onClick = {
                            if (!isMultiMode) {
                                isMultiMode = true
                                isMaxMode = false
                                if (multiRecipients.isEmpty()) {
                                    if (liquidRecipient != null || amountInput.isNotBlank()) {
                                        multiRecipients.add(
                                            Pair(
                                                liquidRecipient?.address ?: recipientAddress.trim(),
                                                amountInput,
                                            ),
                                        )
                                    }
                                    if (multiRecipients.isEmpty()) {
                                        multiRecipients.add("" to "")
                                    }
                                    if (multiRecipients.size < 2) {
                                        multiRecipients.add("" to "")
                                    }
                                }
                                showMultiDialog = true
                            } else {
                                isMultiMode = false
                                onResetSend()
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                if (isMultiMode) {
                    RecipientsSummaryCard(
                        modifier = Modifier.clickable { showMultiDialog = true },
                        accentColor = LiquidTeal,
                        onAddRecipient = {
                            multiRecipients.add("" to "")
                            showMultiDialog = true
                        },
                    ) {
                            if (multiRecipientList.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.loc_8a1057a2),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary.copy(alpha = 0.5f),
                                )
                            } else {
                                multiRecipientList.forEachIndexed { index, recipient ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = recipient.address.take(10) + "..." + recipient.address.takeLast(6),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (privacyMode) LIQUID_HIDDEN_AMOUNT else formatLiquidAmount(recipient.amountSats.toLong(), useSats),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LiquidTeal,
                                        )
                                    }
                                    if (index < multiRecipientList.lastIndex) {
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
                                                R.plurals.liquid_total_recipients_format,
                                                multiRecipientList.size,
                                                multiRecipientList.size,
                                            ),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSecondary,
                                    )
                                    Text(
                                        text = if (privacyMode) LIQUID_HIDDEN_AMOUNT else formatLiquidAmount(multiTotalSats, useSats),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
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
                } else {
                    val onRecipientInput: (String) -> Unit =
                        onRecipientInput@{ input ->
                            onClearExternalOriginNotice()
                            val normalized = input.trim()
                            when (val parsed = parseSendRecipient(normalized, context)) {
                                is ParsedSendRecipient.Liquid -> {
                                    recipientAddress = parsed.address
                                    amountInput = parsed.amountSats?.let { formatLiquidInputAmount(it, useSats, isUsdMode, btcPrice) }.orEmpty()
                                    parsed.label?.let {
                                        labelText = it
                                        showLabelField = true
                                    }
                                    isMaxMode = false
                                }

                                else -> {
                                    recipientAddress = normalized
                                    if (normalized.isEmpty()) {
                                        amountInput = ""
                                    }
                                }
                            }
                        }
                    IbisTextField(
                        value = recipientAddress,
                        onValueChange = onRecipientInput,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.loc_4622d13c),
                                color = TextSecondary.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailingIcon = {
                            ScanPasteIcons(
                                onScan = { showQrScanner = true },
                                onPaste = onRecipientInput,
                                tint = LiquidTeal,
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
                                focusedBorderColor = if (addressValidationError != null && recipientAddress.isNotBlank()) AccentRed else LiquidTeal,
                                unfocusedBorderColor = if (addressValidationError != null && recipientAddress.isNotBlank()) AccentRed else BorderColor,
                                errorBorderColor = AccentRed,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                cursorColor = LiquidTeal,
                            ),
                    )
                    val previewText =
                        when (parsedRecipient) {
                            is ParsedSendRecipient.Liquid -> parsedRecipient.address                            else -> null
                        }
                    if (previewText != null) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            recipientModeBadges.forEach { badge ->
                                RecipientModeBadgeChip(badge = badge)
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                RecipientAddressPreview(address = previewText, topPadding = 0.dp)
                            }
                        }
                    } else if (recipientModeBadges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recipientModeBadges.forEach { badge ->
                                RecipientModeBadgeChip(badge = badge)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!isMultiMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isAssetMode) {
                            Text(
                                text = stringResource(R.string.common_amount_ticker_format, sendAsset.ticker),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        } else {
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
                                        .clickable(enabled = isUsdAmountModeAvailable) {
                                            cycleAmountModeInput(amountInput, isUsdMode, useSats, btcPrice)?.let { cycle ->
                                                amountInput = cycle.input
                                                isUsdMode = cycle.isUsdMode
                                                isMaxMode = false
                                                if (cycle.flipDenomination) useSats = !useSats
                                            }
                                        },
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = LiquidTeal.copy(alpha = 0.15f),
                                ),
                                border = BorderStroke(1.dp, LiquidTeal),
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
                                    color = LiquidTeal,
                                    modifier = Modifier.padding(IbisSpacing.RowCompact),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    val conversionText =
                        if (isAssetMode) {
                            null
                        } else if (amountInput.isNotEmpty() && amountSats > 0 && btcPrice != null && btcPrice > 0) {
                            if (privacyMode) {
                                "≈ $LIQUID_HIDDEN_AMOUNT"
                            } else if (isUsdMode) {
                                "≈ ${formatLiquidAmount(amountSats, useSats)}"
                            } else {
                                "≈ ${formatLiquidUsd(amountSats, btcPrice, fiatCurrency)}"
                            }
                        } else {
                            null
                        }

                    IbisTextField(
                        value = amountInput,
                        onValueChange = { value ->
                            onClearExternalOriginNotice()
                            isMaxMode = false
                            amountInput =
                                if (isAssetMode) {
                                    filterAssetAmountInput(value, sendAsset.precision)
                                } else {
                                    filterLiquidAmountInput(
                                        value = value,
                                        useSats = useSats,
                                        isUsdMode = isUsdMode,
                                    )
                                }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text =
                                    when {
                                        isAssetMode -> "0.00"
                                        isUsdMode -> "0.00"
                                        useSats -> "0"
                                        else -> "0.00000000"
                                    },
                                color = TextSecondary.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        enabled = true,
                        suffix =
                            if (conversionText != null) {
                                {
                                    Text(
                                        text = conversionText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = LiquidTeal,
                                    )
                                }
                            } else {
                                null
                            },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        isError = amountFieldInlineError != null,
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor =
                                    when {
                                        amountFieldInlineError != null -> AccentRed
                                        isMaxMode -> LiquidTeal
                                        else -> BorderColor
                                    },
                                unfocusedBorderColor =
                                    when {
                                        amountFieldInlineError != null -> AccentRed
                                        isMaxMode -> LiquidTeal
                                        else -> BorderColor
                                    },
                                disabledBorderColor = BorderColor,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                disabledTextColor = TextSecondary,
                                cursorColor = LiquidTeal,
                            ),
                    )

                    if (amountFieldInlineError != null && amountInput.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = amountFieldInlineError,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningYellow,
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    AvailableBalanceMaxRow(
                        amountText =
                            when {
                                privacyMode -> LIQUID_HIDDEN_AMOUNT
                                isAssetMode -> formatCoinControlAssetAmount(sendAsset, availableSats)
                                else -> formatLiquidAmount(availableSats, useSats)
                            },
                        fiatText =
                            if (!isAssetMode && btcPrice != null && btcPrice > 0 && !privacyMode) {
                                " · ${formatLiquidUsd(availableSats, btcPrice, fiatCurrency)}"
                            } else {
                                null
                            },
                        accentColor = LiquidTeal,
                        isMaxMode = isMaxMode,
                        maxEnabled = liquidState.isInitialized && isMaxAvailable,
                        fadeWhenDisabled = true,
                        onMaxClick = {
                            if (isMaxMode) {
                                isMaxMode = false
                                amountInput = ""
                            } else {
                                isMaxMode = true
                                isUsdMode = false
                                amountInput =
                                    if (isAssetMode) {
                                        val divisor = 10.0.pow(sendAsset.precision.toDouble())
                                        val full =
                                            String.format(
                                                Locale.US,
                                                "%.${sendAsset.precision}f",
                                                availableSats.toDouble() / divisor,
                                            )
                                        full.trimEnd('0').trimEnd('.')
                                    } else if (useSats) {
                                        availableSats.toString()
                                    } else {
                                        formatLiquidInputAmount(
                                            availableSats,
                                            useSats = false,
                                            isUsdMode = false,
                                            btcPrice = btcPrice,
                                        )
                                    }
                            }
                        },
                    )
                }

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
                                .clickable(enabled = liquidState.isInitialized) { showLabelField = !showLabelField },
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor =
                                    if (showLabelField || labelText.isNotBlank()) {
                                        LiquidTeal.copy(alpha = 0.15f)
                                    } else {
                                        DarkSurface
                                    },
                            ),
                        border = BorderStroke(1.dp, if (showLabelField || labelText.isNotBlank()) LiquidTeal else BorderColor),
                    ) {
                        Text(
                            text = stringResource(R.string.loc_cf667fec),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showLabelField || labelText.isNotBlank()) LiquidTeal else TextSecondary,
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
                                    focusedBorderColor = LiquidTeal,
                                    unfocusedBorderColor = BorderColor,
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    cursorColor = LiquidTeal,
                                ),
                            enabled = liquidState.isInitialized,
                            textStyle = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LiquidFeeRateSection(
                    feeRateInput = feeRateInput,
                    onFeeRateChange = { input ->
                        if (input.isEmpty() || input.matches(AmountInputPatterns.ANY_DECIMAL_REGEX)) {
                            feeRateInput = input
                            input.toDoubleOrNull()?.let {
                                feeRate = it
                            }
                        }
                    },
                    preview = preview,
                    useSats = useSats,
                    btcPrice = btcPrice,
                    fiatCurrency = fiatCurrency,
                    privacyMode = privacyMode,
                )

                if (!liquidState.isInitialized) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = liquidState.error ?: stringResource(R.string.liquid_wallet_not_ready),
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningYellow,
                    )
                }

            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        IbisPrimaryButton(
            onClick = {
                if (requireCoinControl && selectedUtxos.isEmpty()) {
                    showCoinControl = true
                    return@IbisPrimaryButton
                }
                if (isMultiMode) {
                    showConfirmDialog = true
                    onPreviewLiquidSendMulti(
                        multiRecipientList,
                        feeRate,
                        selectedUtxoSnapshot.ifEmpty { null },
                        txLabel,
                    )
                } else {
                    showConfirmDialog = true
                    val btnAssetId = (parsedRecipient as? ParsedSendRecipient.Liquid)?.assetId ?: draft.assetId
                    val btnIsAssetSend = btnAssetId != null && !LiquidAsset.isPolicyAsset(btnAssetId)
                    if (btnIsAssetSend) {
                        onPreviewAssetSend(
                            liquidRecipient?.address ?: recipientAddress.trim(),
                            amountSats,
                            btnAssetId,
                            feeRate,
                            selectedUtxoSnapshot.ifEmpty { null },
                            txLabel,
                        )
                    } else {
                        onPreviewLiquidSend(
                            liquidRecipient?.address ?: recipientAddress.trim(),
                            amountSats,
                            feeRate,
                            selectedUtxoSnapshot.ifEmpty { null },
                            isMaxMode,
                            txLabel,
                        )
                    }
                }
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            enabled = canReview,
            accentColor = LiquidTeal,
        ) {
            Text(
                text =
                    when {
                        isLiquidWatchOnly -> stringResource(R.string.loc_pset_review)
                        else -> stringResource(R.string.loc_81f5c0cf)
                    },
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (isLiquidWatchOnly) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.loc_pset_qr_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = WarningYellow,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun LiquidFeeRateSection(
    feeRateInput: String,
    onFeeRateChange: (String) -> Unit,
    preview: LiquidSendPreview?,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.loc_943c89b7),
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
        )
        preview?.feeSats?.let { feeSats ->
            val vBytesDisplay = preview.txVBytes?.let(::formatVBytes)
            val usdFee =
                if (btcPrice != null && btcPrice > 0 && !privacyMode) {
                    " · ${formatLiquidUsd(feeSats, btcPrice, fiatCurrency)}"
                } else {
                    ""
                }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text =
                    run {
                        val feeText =
                            if (privacyMode) {
                                "$LIQUID_HIDDEN_AMOUNT${vBytesDisplay?.let { " ($it vB)" }.orEmpty()}"
                            } else {
                                "${formatLiquidAmount(feeSats, useSats)}$usdFee${
                                    vBytesDisplay?.let { " ($it vB)" }.orEmpty()
                                }"
                            }
                        stringResource(R.string.liquid_est_fee_format, feeText)
                    },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        IbisTextField(
            value = feeRateInput,
            onValueChange = onFeeRateChange,
            modifier = Modifier.fillMaxWidth(),
            suffix = {
                Text(
                    text = stringResource(R.string.loc_aedd48eb),
                    color = TextSecondary.copy(alpha = 0.7f),
                )
            },
            supportingText = {
                Text(
                    text = stringResource(R.string.loc_149818bf),
                    color = TextSecondary,
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(8.dp),
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LiquidTeal,
                    unfocusedBorderColor = BorderColor,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = LiquidTeal,
                ),
        )
    }
}

private fun resolveLiquidDraftFeeRate(draft: SendScreenDraft): Double {
    return if (draft.feeRate <= MIN_LIQUID_FEE_RATE || draft.feeRate == SendScreenDraft().feeRate) {
        MIN_LIQUID_FEE_RATE
    } else {
        draft.feeRate
    }
}

@Composable
private fun LiquidSendConfirmationDialog(
    sendState: LiquidSendState,
    isLiquidWatchOnly: Boolean,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
    onSign: () -> Unit = {},
    onUnsign: () -> Unit = {},
    signedBase64: String? = null,
    onLoadUnsigned: suspend () -> String? = { null },
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val preview = currentLiquidSendPreview(sendState)
    var showExportDialog by remember { mutableStateOf(false) }
    val dialogKind =
        preview?.kind ?: when (sendState) {
            is LiquidSendState.Estimating -> sendState.kind
            else -> null
        }
    val canDismissDialog =
        when (sendState) {
            is LiquidSendState.Sending -> sendState.canDismiss
            is LiquidSendState.Signing -> false
            else -> true
        }
    val isSigning = sendState is LiquidSendState.Signing
    val isSigned = sendState is LiquidSendState.Signed
    val exportAvailable =
        !isLiquidWatchOnly &&
            (
                sendState is LiquidSendState.ReviewReady ||
                    sendState is LiquidSendState.Signing ||
                    sendState is LiquidSendState.Signed
            )
    ScrollableDialogSurface(
        onDismissRequest = {
            if (canDismissDialog) {
                onDismiss()
            }
        },
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = canDismissDialog,
                dismissOnClickOutside = canDismissDialog,
            ),
        containerColor = DarkSurface,
        actions = {
            when (sendState) {
                is LiquidSendState.Estimating -> {
                    IbisPrimaryButton(
                        onClick = { },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        enabled = false,
                        accentColor = LiquidTeal,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = LiquidTeal,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.loc_41389778),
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
                    ) {
                        Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                    }
                }
                is LiquidSendState.ReviewReady,
                is LiquidSendState.Signing,
                is LiquidSendState.Signed,
                -> {
                    val signError = (sendState as? LiquidSendState.ReviewReady)?.signError
                    if (!isLiquidWatchOnly) {
                        SignTransactionRow(
                            checked = isSigned,
                            enabled = (!isSigning && sendState is LiquidSendState.ReviewReady) || isSigned,
                            isSigning = isSigning,
                            accentColor = LiquidTeal,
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
                        enabled = !isSigning && (isSigned || isLiquidWatchOnly),
                        accentColor = LiquidTeal,
                    ) {
                        if (isSigning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = LiquidTeal,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.send_review_signing),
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
                                    if (isLiquidWatchOnly) {
                                        stringResource(R.string.liquid_create_pset)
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
                        enabled = !isSigning,
                    ) {
                        Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                    }
                }

                is LiquidSendState.Sending -> {
                    IbisPrimaryButton(
                        onClick = { },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        enabled = false,
                        accentColor = LiquidTeal,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = LiquidTeal,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.liquid_send_status_sending),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                            textAlign = TextAlign.Center,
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
                        enabled = sendState.canDismiss,
                    ) {
                        Text(
                            text =
                                if (sendState.canDismiss) {
                                    stringResource(R.string.loc_d2c0aec0)
                                } else {
                                    stringResource(R.string.loc_51bac044)
                                },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                is LiquidSendState.Success,
                is LiquidSendState.Failed,
                LiquidSendState.Idle,
                -> {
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
                        Text(stringResource(R.string.loc_d2c0aec0), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
    ) {
                ReviewTransactionHeader(
                    title =
                        dialogKind?.let { liquidSendDialogTitle(sendState, it, isLiquidWatchOnly) }
                            ?: stringResource(R.string.loc_81f5c0cf),
                    accentColor = LiquidTeal,
                    showExport = exportAvailable,
                    exportEnabled = (!isSigning && sendState is LiquidSendState.ReviewReady) || isSigned,
                    onExport = { showExportDialog = true },
                )

                Spacer(modifier = Modifier.height(16.dp))

                when (sendState) {
                    is LiquidSendState.Estimating -> {
                        if (preview != null) {
                            LiquidSendReviewContent(
                                preview = preview,
                                useSats = useSats,
                                btcPrice = btcPrice,
                                fiatCurrency = fiatCurrency,
                                privacyMode = privacyMode,
                            )
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = LiquidTeal,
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
                        }
                    }
                    is LiquidSendState.ReviewReady,
                    is LiquidSendState.Signing,
                    is LiquidSendState.Signed,
                    -> LiquidSendReviewContent(
                        preview = preview ?: return@ScrollableDialogSurface,
                        useSats = useSats,
                        btcPrice = btcPrice,
                        fiatCurrency = fiatCurrency,
                        privacyMode = privacyMode,
                    )

                    is LiquidSendState.Sending ->
                        LiquidSendProgressContent(
                            sendState = sendState,
                            useSats = useSats,
                            btcPrice = btcPrice,
                            fiatCurrency = fiatCurrency,
                            privacyMode = privacyMode,
                        )

                    is LiquidSendState.Success -> {
                        val successPreview = sendState.preview
                        val successAsset = successPreview.resolvedAsset
                        val successAmount =
                            when {
                                privacyMode -> LIQUID_HIDDEN_AMOUNT
                                successPreview.kind == LiquidSendKind.LIQUID_ASSET -> {
                                    val raw = successPreview.totalRecipientSats ?: 0L
                                    val divisor = 10.0.pow(successAsset.precision.toDouble())
                                    val value =
                                        String.format(
                                            Locale.US,
                                            "%.${successAsset.precision}f",
                                            raw.toDouble() / divisor,
                                        )
                                    "${value.trimEnd('0').trimEnd('.')} ${successAsset.ticker}"
                                }
                                else ->
                                    formatLiquidAmount(
                                        successPreview.totalRecipientSats ?: 0L,
                                        useSats,
                                    )
                            }
                        val feeSats = successPreview.feeSats ?: 0L
                        val totalSats = (successPreview.totalRecipientSats ?: 0L) + feeSats
                        val amountLines =
                            if (successPreview.kind == LiquidSendKind.LIQUID_ASSET) {
                                emptyList()
                            } else {
                                buildList {
                                    if (feeSats > 0) {
                                        add(
                                            SendReceiptLine(
                                                label = stringResource(R.string.loc_f72cc482),
                                                value = "-${formatLiquidAmount(feeSats, useSats)}",
                                                valueColor = LiquidTeal,
                                                valueSubtext =
                                                    liquidReviewUsdSubtext(feeSats, btcPrice, fiatCurrency, privacyMode),
                                            ),
                                        )
                                    }
                                    add(
                                        SendReceiptLine(
                                            label = stringResource(R.string.loc_03eece5a),
                                            value = "-${formatLiquidAmount(totalSats, useSats)}",
                                            emphasize = true,
                                            valueSubtext =
                                                liquidReviewUsdSubtext(totalSats, btcPrice, fiatCurrency, privacyMode),
                                        ),
                                    )
                                }
                            }
                        SendSuccessSection(
                            amountText = successAmount,
                            accentColor = LiquidTeal,
                            recipient = successPreview.recipientDisplay,
                            lines = amountLines,
                            amountFiatText =
                                if (successPreview.kind == LiquidSendKind.LIQUID_ASSET) {
                                    null
                                } else {
                                    liquidReviewUsdSubtext(
                                        successPreview.totalRecipientSats ?: 0L,
                                        btcPrice,
                                        fiatCurrency,
                                        privacyMode,
                                    )
                                },
                        )
                    }

                    is LiquidSendState.Failed -> {
                        Text(
                            text = stringResource(R.string.ln_node_status_failed),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = AccentRed,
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
                                sendState.error.ifBlank {
                                    stringResource(R.string.ln_node_status_failed)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentRed,
                        )
                        sendState.refundAddress?.let { refundAddress ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.loc_ebed1e21),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = refundAddress,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = TextTertiary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    LiquidSendState.Idle -> Unit
                }
    }

    if (showExportDialog) {
        TransactionExportDialog(
            format = TransactionExportFormat.PSET,
            loadUnsigned = onLoadUnsigned,
            signedBase64 = signedBase64,
            accentColor = LiquidTeal,
            onDismiss = { showExportDialog = false },
        )
    }
}

@Composable
private fun LiquidSendReviewContent(
    preview: LiquidSendPreview,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
) {
    if (preview.kind == LiquidSendKind.LIQUID_ASSET) {
        AssetSendReviewContent(
            preview = preview,
            useSats = useSats,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
        )
        return
    }
    val accentColor = LiquidTeal
    val destinationLabel = stringResource(R.string.loc_eaf579ea)
    val feeSubtitle =
        preview.txVBytes
            ?.takeIf { it > 0.0 }
            ?.let { "${formatFeeRate(preview.feeRate)} sat/vB • ${formatVBytes(it)} vB" }
            ?: "${formatFeeRate(preview.feeRate)} sat/vB"

    if (preview.recipients.size > 1) {
        Text(
            text = destinationLabel,
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text =
                pluralStringResource(
                    R.plurals.liquid_recipients_count_liquid_format,
                    preview.recipients.size,
                    preview.recipients.size,
                ),
            style = MaterialTheme.typography.bodyLarge,
            color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(160.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = preview.recipients,
                key = { recipient -> "${recipient.address}:${recipient.amountSats}" },
            ) { recipient ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recipient.address.take(12) + "..." + recipient.address.takeLast(8),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = TextPrimary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text =
                                liquidReviewAmountText(
                                    value = recipient.amountSats.toLong(),
                                    useSats = useSats,
                                    privacyMode = privacyMode,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = accentColor,
                        )
                        liquidReviewUsdSubtext(recipient.amountSats.toLong(), btcPrice, fiatCurrency, privacyMode)?.let { usdText ->
                            Text(
                                text = usdText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextTertiary,
                            )
                        }
                    }
                }
            }
        }
    } else {
        Text(
            text = destinationLabel,
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = abbreviateMiddle(preview.recipientDisplay),
            style = MaterialTheme.typography.bodyLarge,
            fontFamily = FontFamily.Monospace,
            color = TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }

    preview.label?.let { label ->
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
            color = accentColor,
        )
    }

    preview.note?.let { note ->
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.bodyLarge,
            color = TextTertiary,
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
    ReviewDivider()
    Spacer(modifier = Modifier.height(16.dp))

    val reviewInputs = liquidReviewInputLines(preview.inputs, useSats, privacyMode)
    var reviewInputsExpanded by remember { mutableStateOf(false) }
    preview.totalRecipientSats?.let { amountSats ->
        ReviewAmountRow(
            label = stringResource(R.string.send_review_sending_label),
            valueText = liquidReviewAmountText(amountSats, useSats, privacyMode, "-"),
            valueSubtext = liquidReviewUsdSubtext(amountSats, btcPrice, fiatCurrency, privacyMode),
            color = AccentRed,
            footer = {
                SendReviewInputsHeader(
                    count = reviewInputs.size,
                    expanded = reviewInputsExpanded,
                    onToggle = { reviewInputsExpanded = !reviewInputsExpanded },
                )
            },
        )
        if (reviewInputsExpanded) {
            SendReviewInputsList(inputs = reviewInputs)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    preview.changeAddress?.let { changeAddress ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
            ) {
                Text(
                    text = stringResource(R.string.loc_e09d7895),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                Text(
                    text = changeAddress.take(8) + "..." + changeAddress.takeLast(8),
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary.copy(alpha = 0.7f),
                )
            }
            preview.changeSats?.takeIf { it > 0L }?.let { changeSats ->
                Column(
                    modifier = Modifier.widthIn(min = 96.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = liquidReviewAmountText(changeSats, useSats, privacyMode, "+"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = SuccessGreen,
                        textAlign = TextAlign.End,
                        softWrap = false,
                    )
                    liquidReviewUsdSubtext(changeSats, btcPrice, fiatCurrency, privacyMode)?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextTertiary,
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    preview.feeSats?.let { feeSats ->
        ReviewAmountRow(
            label = stringResource(R.string.liquid_network_fee_label),
            subtitle = feeSubtitle,
            valueText = liquidReviewAmountText(feeSats, useSats, privacyMode, "-"),
            valueSubtext = liquidReviewUsdSubtext(feeSats, btcPrice, fiatCurrency, privacyMode),
            color = accentColor,
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    preview.totalSpendSats?.let { total ->
        ReviewDivider()
        Spacer(modifier = Modifier.height(16.dp))
        ReviewAmountRow(
            label = stringResource(R.string.loc_03eece5a),
            valueText = liquidReviewAmountText(total, useSats, privacyMode, "-"),
            valueSubtext = liquidReviewUsdSubtext(total, btcPrice, fiatCurrency, privacyMode),
            color = AccentRed,
            bold = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    preview.selectedUtxoCount.takeIf { it > 0 }?.let { count ->
        Text(
            text = pluralStringResource(
                R.plurals.loc_f9bcfb07,
                count,
                count,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun AssetSendReviewContent(
    preview: LiquidSendPreview,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
) {
    val asset = preview.resolvedAsset
    val ticker = asset.ticker
    val assetInputs = assetReviewInputLines(preview.inputs, useSats, privacyMode)
    var assetInputsExpanded by remember { mutableStateOf(false) }

    fun formatAssetValue(rawAmount: Long): String {
        if (privacyMode) return LIQUID_HIDDEN_AMOUNT
        return formatLiquidAssetValue(rawAmount, asset)
    }

    Text(
        text = stringResource(R.string.loc_eaf579ea),
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary,
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = abbreviateMiddle(preview.recipientDisplay, prefixChars = 16, suffixChars = 16, maxLength = 96),
        style = MaterialTheme.typography.bodyLarge,
        fontFamily = FontFamily.Monospace,
        color = TextPrimary,
        maxLines = 1,
    )

    preview.label?.let { label ->
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.loc_cf667fec),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = LiquidTeal,
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
    ReviewDivider()
    Spacer(modifier = Modifier.height(16.dp))

    preview.totalRecipientSats?.let { amount ->
        ReviewAmountRow(
            label = stringResource(R.string.send_review_sending_label),
            subtitle = stringResource(R.string.liquid_asset_payment_format, ticker),
            valueText = if (privacyMode) LIQUID_HIDDEN_AMOUNT else "-${formatAssetValue(amount)} $ticker",
            valueSubtext = null,
            color = AccentRed,
            footer = {
                SendReviewInputsHeader(
                    count = assetInputs.size,
                    expanded = assetInputsExpanded,
                    onToggle = { assetInputsExpanded = !assetInputsExpanded },
                )
            },
        )
        if (assetInputsExpanded) {
            SendReviewInputsList(inputs = assetInputs)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    preview.feeSats?.let { feeSats ->
        val feeRateInfo =
            preview.txVBytes
                ?.takeIf { it > 0.0 }
                ?.let {
                    "${formatFeeRate(preview.feeRate)} sat/vB • ${formatVBytes(it)} vB"
                }
                ?: "${formatFeeRate(preview.feeRate)} sat/vB"
        LiquidReviewFeeRow(
            label = stringResource(R.string.liquid_network_fee_label),
            valueText = liquidReviewAmountText(feeSats, useSats, privacyMode, "-"),
            subtext = if (privacyMode) null else feeRateInfo,
            valueSubtext = liquidReviewUsdSubtext(feeSats, btcPrice, fiatCurrency, privacyMode),
            valueColor = WarningYellow,
        )
    }

    Spacer(modifier = Modifier.height(16.dp))
    ReviewDivider()
    Spacer(modifier = Modifier.height(16.dp))

    preview.totalRecipientSats?.let { amount ->
        ReviewAmountRow(
            label = stringResource(R.string.loc_03eece5a),
            valueText = if (privacyMode) LIQUID_HIDDEN_AMOUNT else "-${formatAssetValue(amount)} $ticker",
            valueSubtext = preview.feeSats?.let { fee ->
                if (privacyMode) {
                    null
                } else {
                    stringResource(
                        R.string.liquid_fee_suffix_format,
                        "+ ${liquidReviewAmountText(fee, useSats, false, "")}",
                    )
                }
            },
            color = AccentRed,
            bold = true,
        )
        Spacer(modifier = Modifier.height(12.dp))
    }

    preview.selectedUtxoCount.takeIf { it > 0 }?.let { count ->
        Text(
            text = pluralStringResource(
                R.plurals.loc_c7ee4baa,
                count,
                count,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
    }
}

@Composable
private fun LiquidReviewFeeRow(
    label: String,
    valueText: String,
    subtext: String? = null,
    valueSubtext: String? = null,
    emphasize: Boolean = false,
    valueColor: Color = WarningYellow,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                fontWeight = if (emphasize) FontWeight.Medium else FontWeight.Normal,
            )
            subtext?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextTertiary,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = valueText,
                style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleMedium,
                color = if (emphasize) TextPrimary else valueColor,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
            )
            valueSubtext?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextTertiary,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

private fun liquidReviewAmountText(
    value: Long,
    useSats: Boolean,
    privacyMode: Boolean,
    prefix: String = "",
): String {
    return if (privacyMode) {
        LIQUID_HIDDEN_AMOUNT
    } else {
        "$prefix${formatLiquidAmount(value, useSats)}"
    }
}

private fun liquidReviewUsdSubtext(
    value: Long,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
): String? {
    if (privacyMode || btcPrice == null || btcPrice <= 0.0) {
        return null
    }
    return formatLiquidUsd(value, btcPrice, fiatCurrency)
}

private fun abbreviateMiddle(
    value: String,
    prefixChars: Int = 18,
    suffixChars: Int = 14,
    maxLength: Int = 72,
): String {
    if (value.length <= maxLength) return value
    return value.take(prefixChars) + "..." + value.takeLast(suffixChars)
}

@Composable
private fun LiquidCoinControlDialog(
    utxos: List<UtxoInfo>,
    selectedUtxos: List<UtxoInfo>,
    useSats: Boolean,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean,
    spendUnconfirmed: Boolean,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    onUtxoToggle: (UtxoInfo) -> Unit,
    onSelectAll: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val totalSelected = selectedUtxos.sumOf { it.amountSats.toLong() }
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
        SecureDialogSideEffect()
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
                    text = stringResource(R.string.loc_47914d64),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                )

                Spacer(modifier = Modifier.height(8.dp))

                val totalSelectedText =
                    if (selectedUtxos.isNotEmpty()) {
                        if (privacyMode) {
                            stringResource(
                                R.string.coin_control_selected_summary_format,
                                selectedUtxos.size,
                                LIQUID_HIDDEN_AMOUNT,
                            )
                        } else {
                            val baseText =
                                stringResource(
                                    R.string.coin_control_selected_summary_format,
                                    selectedUtxos.size,
                                    formatLiquidAmount(totalSelected, useSats),
                                )
                            if (btcPrice != null && btcPrice > 0) {
                                "$baseText · ${formatLiquidUsd(totalSelected, btcPrice, fiatCurrency)}"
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
                    color = if (selectedUtxos.isNotEmpty()) LiquidTeal else TextSecondary,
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
                        Text(stringResource(R.string.loc_27833d8a), color = LiquidTeal)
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
                    accentColor = LiquidTeal,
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
                            accentColor = LiquidTeal,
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
                    accentColor = LiquidTeal,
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

@Composable
private fun LiquidMultiRecipientDialog(
    recipients: MutableList<Pair<String, String>>,
    useSats: Boolean,
    isUsdMode: Boolean,
    btcPrice: Double?,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean,
    availableSats: Long,
    coinControlAsset: LiquidAsset? = null,
    selectedUtxoCount: Int,
    estimatedFeeSats: Long?,
    validRecipientCount: Int,
    totalSendingSats: Long,
    previewError: String?,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var qrScanRecipientIndex by remember { mutableIntStateOf(-1) }

    if (qrScanRecipientIndex >= 0) {
        QrScannerDialog(
            onCodeScanned = { code ->
                val parsed = parseSendRecipient(code.trim(), context)
                val index = qrScanRecipientIndex
                if (index in recipients.indices && parsed is ParsedSendRecipient.Liquid) {
                    val amount =
                        parsed.amountSats?.let { formatLiquidInputAmount(it, useSats, isUsdMode, btcPrice) }
                            ?: recipients[index].second
                    recipients[index] = parsed.address to amount
                }
                qrScanRecipientIndex = -1
            },
            onDismiss = { qrScanRecipientIndex = -1 },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        SecureDialogSideEffect()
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
                        color = TextPrimary,
                    )
                    TextButton(onClick = onDone) {
                        Text(stringResource(R.string.loc_b01f4f95), color = LiquidTeal)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                ) {
                    recipients.forEachIndexed { index, (address, amount) ->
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
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSecondary,
                                    )
                                    if (recipients.size > 2) {
                                        TextButton(
                                            onClick = { recipients.removeAt(index) },
                                            contentPadding = PaddingValues(0.dp),
                                        ) {
                                            Text(stringResource(R.string.loc_6f2c1806), style = MaterialTheme.typography.labelSmall, color = AccentRed)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                IbisTextField(
                                    value = address,
                                    onValueChange = { recipients[index] = it.trim() to amount },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text(stringResource(R.string.loc_4622d13c), color = TextSecondary.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    trailingIcon = {
                                        ScanPasteIcons(
                                            onScan = { qrScanRecipientIndex = index },
                                            onPaste = { text ->
                                                val parsed = parseSendRecipient(text, context)
                                                if (parsed is ParsedSendRecipient.Liquid) {
                                                    val amt =
                                                        parsed.amountSats?.let { formatLiquidInputAmount(it, useSats, isUsdMode, btcPrice) }
                                                            ?: amount
                                                    recipients[index] = parsed.address to amt
                                                } else {
                                                    recipients[index] = text to amount
                                                }
                                            },
                                            tint = LiquidTeal,
                                            scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                                        )
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(8.dp),
                                    textStyle = MaterialTheme.typography.bodySmall,
                                    colors =
                                        OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = LiquidTeal,
                                            unfocusedBorderColor = BorderColor,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary,
                                            cursorColor = LiquidTeal,
                                        ),
                                )
                                if (address.isNotBlank() &&
                                    parseSendRecipient(address, context) is ParsedSendRecipient.Liquid
                                ) {
                                    RecipientAddressPreview(address = address)
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                IbisTextField(
                                    value = amount,
                                    onValueChange = { value ->
                                        recipients[index] =
                                            address to filterLiquidAmountInput(
                                                value = value,
                                                useSats = useSats,
                                                isUsdMode = isUsdMode,
                                            )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = {
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.common_amount_ticker_format,
                                                    when {
                                                        isUsdMode -> fiatCurrency
                                                        useSats -> stringResource(R.string.loc_9384ed0d)
                                                        else -> "BTC"
                                                    },
                                                ),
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
                                            focusedBorderColor = LiquidTeal,
                                            unfocusedBorderColor = BorderColor,
                                            focusedTextColor = TextPrimary,
                                            unfocusedTextColor = TextPrimary,
                                            cursorColor = LiquidTeal,
                                        ),
                                )

                                val addressError = liquidMultiRecipientError(address, context)
                                if (addressError != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = addressError,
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

                OutlinedButton(
                    onClick = { recipients.add("" to "") },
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

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BorderColor),
                )

                Spacer(modifier = Modifier.height(8.dp))

                previewError?.let {
                    if (validRecipientCount > 0) {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningYellow,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                val feeSats = estimatedFeeSats ?: 0L
                val totalWithFee = totalSendingSats + feeSats
                val remainingSats = availableSats - totalWithFee
                val overBudget = remainingSats < 0L && validRecipientCount > 0

                if (validRecipientCount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.send_sending_recipients_format,
                                    validRecipientCount,
                                    validRecipientCount,
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Text(
                            text =
                                if (privacyMode) {
                                    LIQUID_HIDDEN_AMOUNT
                                } else {
                                    formatLiquidAmount(totalSendingSats, useSats)
                                },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = TextPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }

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
                            text =
                                if (privacyMode) {
                                    LIQUID_HIDDEN_AMOUNT
                                } else {
                                    formatLiquidAmount(estimatedFeeSats, useSats)
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = LiquidTeal,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }

                Spacer(modifier = Modifier.height(2.dp))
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
                        text =
                            if (privacyMode) {
                                LIQUID_HIDDEN_AMOUNT
                            } else if (coinControlAsset != null) {
                                formatCoinControlAssetAmount(coinControlAsset, availableSats)
                            } else {
                                formatLiquidAmount(availableSats, useSats)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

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
                        text =
                            if (privacyMode) {
                                LIQUID_HIDDEN_AMOUNT
                            } else {
                                formatLiquidAmount(maxOf(0L, remainingSats), useSats)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (overBudget) AccentRed else SuccessGreen,
                    )
                }

                if (overBudget) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text =
                            stringResource(
                                R.string.liquid_total_exceeds_format,
                                formatLiquidAmount(-remainingSats, useSats),
                            ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AccentRed,
                    )
                }

            }
        }
    }
}

private fun currentLiquidSendPreview(sendState: LiquidSendState): LiquidSendPreview? {
    return when (sendState) {
        LiquidSendState.Idle -> null
        is LiquidSendState.Estimating -> sendState.preview
        is LiquidSendState.ReviewReady -> sendState.preview
        is LiquidSendState.Signing -> sendState.preview
        is LiquidSendState.Signed -> sendState.preview
        is LiquidSendState.Sending -> sendState.preview
        is LiquidSendState.Success -> sendState.preview
        is LiquidSendState.Failed -> sendState.preview
    }
}

@Composable
private fun liquidSendDialogTitle(
    sendState: LiquidSendState,
    kind: LiquidSendKind,
    isLiquidWatchOnly: Boolean,
): String {
    return when (sendState) {
        LiquidSendState.Idle,
        is LiquidSendState.Estimating,
        is LiquidSendState.ReviewReady,
        is LiquidSendState.Signing,
        is LiquidSendState.Signed,
        -> when (kind) {
            LiquidSendKind.LBTC,
            LiquidSendKind.LIQUID_ASSET,
            ->
                if (isLiquidWatchOnly) {
                    stringResource(R.string.loc_pset_review)
                } else {
                    stringResource(R.string.loc_81f5c0cf)
                }
        }

        is LiquidSendState.Sending -> stringResource(R.string.liquid_send_status_sending_title)

        is LiquidSendState.Success -> stringResource(R.string.liquid_send_status_sent_title)

        is LiquidSendState.Failed -> stringResource(R.string.liquid_send_status_failed_title)
    }
}

@Composable
private fun LiquidSendProgressContent(
    sendState: LiquidSendState.Sending,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
) {
    val preview = sendState.preview
    val asset = preview.resolvedAsset
    val amountText =
        when {
            privacyMode -> LIQUID_HIDDEN_AMOUNT
            preview.kind == LiquidSendKind.LIQUID_ASSET -> {
                val raw = preview.totalRecipientSats ?: 0L
                val divisor = 10.0.pow(asset.precision.toDouble())
                val value = String.format(Locale.US, "%.${asset.precision}f", raw.toDouble() / divisor)
                "${value.trimEnd('0').trimEnd('.')} ${asset.ticker}"
            }
            else -> formatLiquidAmount(preview.totalRecipientSats ?: 0L, useSats)
        }
    val destination =
        if (preview.recipients.size > 1) {
            pluralStringResource(
                R.plurals.liquid_recipients_count_format,
                preview.recipients.size,
                preview.recipients.size,
            )
        } else {
            abbreviateMiddle(preview.recipientDisplay, prefixChars = 8, suffixChars = 8, maxLength = 40)
        }

    SendSummary(
        amountText = amountText,
        amountSubtext =
            if (preview.kind == LiquidSendKind.LIQUID_ASSET) {
                null
            } else {
                liquidReviewUsdSubtext(
                    preview.totalRecipientSats ?: 0L,
                    btcPrice,
                    fiatCurrency,
                    privacyMode,
                )
            },
        accentColor = LiquidTeal,
        destination = destination,
    )
    Spacer(modifier = Modifier.height(16.dp))

    SendProgressSection(
        message = stringResource(R.string.liquid_send_status_message),
        accentColor = LiquidTeal,
        steps =
            listOf(
                SendStep(
                    title = stringResource(R.string.liquid_send_status_step_review_title),
                    detail = stringResource(R.string.liquid_send_status_step_review_detail),
                    state = SendStepState.Complete,
                ),
                SendStep(
                    title = liquidSendProgressTargetTitle(preview),
                    detail = stringResource(R.string.liquid_send_status_step_sending_detail),
                    state = SendStepState.Active,
                ),
            ),
    )

    val detail =
        sendState.detail?.takeIf { it.isNotBlank() }
            ?: if (sendState.canDismiss) stringResource(R.string.liquid_send_status_background_detail) else null
    detail?.let {
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = it,
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun liquidSendProgressTargetTitle(preview: LiquidSendPreview): String =
    when (preview.kind) {
        LiquidSendKind.LBTC -> stringResource(R.string.liquid_sending_asset_format, "L-BTC")
        LiquidSendKind.LIQUID_ASSET ->
            stringResource(R.string.liquid_sending_asset_format, preview.resolvedAsset.ticker)
    }

private data class RecipientModeBadge(
    val label: String,
    val tint: Color,
)

private fun buildRecipientModeBadges(
    parsedRecipient: ParsedSendRecipient,
): List<RecipientModeBadge> {
    return when (parsedRecipient) {
        is ParsedSendRecipient.Liquid -> listOf(
            RecipientModeBadge("Liquid", LiquidTeal),
        )        else -> emptyList()
    }
}

@Composable
private fun RecipientModeBadgeChip(badge: RecipientModeBadge) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = badge.tint.copy(alpha = 0.12f),
        contentColor = badge.tint,
    ) {
        Text(
            text = badge.label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(IbisSpacing.RowCompact),
        )
    }
}

private fun liquidMultiRecipientError(input: String, context: Context): String? {
    if (input.isBlank()) return null
    return when (val parsed = parseSendRecipient(input.trim())) {
        is ParsedSendRecipient.Liquid -> null
        is ParsedSendRecipient.UnsupportedLightning -> context.getString(R.string.liquid_multi_only_liquid)
        is ParsedSendRecipient.Unknown -> parsed.errorMessage
        else -> context.getString(R.string.liquid_enter_address_hint)
    }
}

private fun parseAssetAmountToBaseUnits(value: String, asset: LiquidAsset): Long {
    if (value.isBlank()) return 0L
    val d = value.toDoubleOrNull() ?: return 0L
    return (d * 10.0.pow(asset.precision.toDouble())).roundToLong()
}

private fun parseLiquidAmountInputToSats(
    value: String,
    useSats: Boolean,
    isUsdMode: Boolean,
    btcPrice: Double?,
): Long {
    return try {
        when {
            value.isBlank() -> 0L
            isUsdMode && btcPrice != null && btcPrice > 0 -> ((value.toDoubleOrNull() ?: 0.0) / btcPrice * 100_000_000).roundToLong()
            useSats -> value.replace(",", "").toLongOrNull() ?: 0L
            else -> ((value.toDoubleOrNull() ?: 0.0) * 100_000_000).roundToLong()
        }
    } catch (_: Exception) {
        0L
    }
}

private fun filterAssetAmountInput(value: String, precision: Int): String {
    val pattern = Regex("^\\d*\\.?\\d{0,$precision}$")
    return if (value.isEmpty() || value.matches(pattern)) value else value.dropLast(1)
}

private fun filterLiquidAmountInput(
    value: String,
    useSats: Boolean,
    isUsdMode: Boolean,
): String {
    return when {
        isUsdMode -> if (value.isEmpty() || value.matches(AmountInputPatterns.TWO_DECIMAL_REGEX)) value else value.dropLast(1)
        useSats -> if (value.isEmpty() || value.matches(AmountInputPatterns.INTEGER_REGEX)) value else value.dropLast(1)
        else -> if (value.isEmpty() || value.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX)) value else value.dropLast(1)
    }
}

private fun formatLiquidInputAmount(
    amountSats: Long,
    useSats: Boolean,
    isUsdMode: Boolean,
    btcPrice: Double?,
): String {
    return when {
        isUsdMode && btcPrice != null && btcPrice > 0 -> {
            val usdValue = (amountSats.toDouble() / 100_000_000.0) * btcPrice
            String.format(Locale.US, "%.2f", usdValue)
        }
        useSats -> amountSats.toString()
        else -> String.format(Locale.US, "%.8f", amountSats / 100_000_000.0).trimEnd('0').trimEnd('.')
    }
}

private fun formatLiquidAmount(amountSats: Long, useSats: Boolean): String {
    return if (useSats) {
        "${"%,d".format(amountSats)} sats"
    } else {
        "${String.format(Locale.US, "%.8f", amountSats / 100_000_000.0).trimEnd('0').trimEnd('.')} BTC"
    }
}

private fun formatLiquidUsd(
    amountSats: Long,
    btcPrice: Double,
    fiatCurrency: String,
): String {
    val usdValue = (amountSats.toDouble() / 100_000_000.0) * btcPrice
    return formatFiat(usdValue, fiatCurrency)
}


// ════════════════════════════════════════════
// Universal Pending Payments Card
// ════════════════════════════════════════════

@Composable
private fun PendingPaymentsCard(
    pendingLiquidTxs: List<LiquidTransaction>,
    pendingCount: Int,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    privacyMode: Boolean,
    useSats: Boolean,
) {
    val expandedItems = remember { mutableStateMapOf<String, Boolean>() }
    val cardBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(expanded, "pending_payments_card")

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandedChange(!expanded) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.loc_23424238),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                PendingCountBadge(count = pendingCount)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = stringResource(if (expanded) R.string.loc_729b34d2 else R.string.loc_b47e7391),
                    tint = LiquidTeal,
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .bringIntoViewRequester(cardBringIntoViewRequester),
                ) {

                    pendingLiquidTxs.forEachIndexed { index, tx ->
                        val txKey = "lbtc_${tx.txid}"
                        val txExpanded = expandedItems[txKey] ?: (pendingCount == 1)
                        val txBringIntoViewRequester =
                            rememberBringIntoViewRequesterOnExpand(txExpanded, "pending_liquid_$txKey")
                        PendingItemHeader(
                            badgeLabel = "Liquid",
                            badgeColor = LiquidTeal,
                            statusLabel = stringResource(R.string.loc_1b684325),
                            expanded = txExpanded,
                            onExpandedChange = { expandedItems[txKey] = it },
                        )
                        AnimatedVisibility(
                            visible = txExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically(),
                        ) {
                            Column(modifier = Modifier.bringIntoViewRequester(txBringIntoViewRequester)) {
                                PendingLiquidTxDetails(
                                    tx = tx,
                                    privacyMode = privacyMode,
                                    useSats = useSats,
                                )
                            }
                        }
                        if (index < pendingLiquidTxs.lastIndex) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = BorderColor)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingCountBadge(count: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(LiquidTeal.copy(alpha = 0.14f))
            .padding(IbisSpacing.RowCompact),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = LiquidTeal,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PendingItemHeader(
    badgeLabel: String,
    badgeColor: Color,
    statusLabel: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onExpandedChange(!expanded) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(badgeColor.copy(alpha = 0.16f))
                .padding(horizontal = 4.dp, vertical = 4.dp),
        ) {
            Text(
                text = badgeLabel,
                style = IbisText.chipLabel,
                color = badgeColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = stringResource(if (expanded) R.string.loc_729b34d2 else R.string.loc_b47e7391),
            tint = TextSecondary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PendingLiquidTxDetails(
    tx: LiquidTransaction,
    privacyMode: Boolean,
    useSats: Boolean,
) {
    Column(modifier = Modifier.padding(start = 4.dp, top = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(stringResource(R.string.loc_890d7574), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(
                    text = if (privacyMode) LIQUID_HIDDEN_AMOUNT
                    else formatLiquidAmount(abs(tx.balanceSatoshi), useSats),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccentRed,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.loc_ae042255), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(
                    text = if (privacyMode) LIQUID_HIDDEN_AMOUNT
                    else formatLiquidAmount(tx.fee, useSats),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        PendingDetailRow(label = stringResource(R.string.loc_13e398d0), value = tx.txid)
        tx.recipientAddress?.let { PendingDetailRow(label = stringResource(R.string.loc_eaf579ea), value = it) }
    }
}

@Composable
private fun PendingDetailRow(
    label: String,
    value: String,
) {
    val context = LocalContext.current
    var showCopied by remember { mutableStateOf(false) }

    LaunchedEffect(showCopied, value) {
        if (!showCopied) return@LaunchedEffect
        delay(1_500.milliseconds)
        showCopied = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = truncatePendingValue(value),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    SecureClipboard.copyAndScheduleClear(context, value)
                    showCopied = true
                },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = stringResource(R.string.common_copy_with_label, label),
                    tint = LiquidTeal,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (showCopied) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.loc_e287255d),
                style = MaterialTheme.typography.bodySmall,
                color = LiquidTeal,
            )
        }
    }
}

private fun truncatePendingValue(value: String, edgeChars: Int = 10): String =
    if (value.length <= edgeChars * 2 + 3) value
    else "${value.take(edgeChars)}...${value.takeLast(edgeChars)}"

private const val MIN_LIQUID_FEE_RATE = 0.1
private const val LIQUID_HIDDEN_AMOUNT = "****"

/** Format a raw Liquid asset amount with the asset's own precision. */
private fun formatLiquidAssetValue(
    rawAmount: Long,
    asset: LiquidAsset,
): String {
    val divisor = 10.0.pow(asset.precision.toDouble())
    val full = String.format(Locale.US, "%.${asset.precision}f", rawAmount.toDouble() / divisor)
    val trimmed = full.trimEnd('0').let { if (it.endsWith('.')) "${it}00" else it }
    return if (trimmed.contains('.') && trimmed.substringAfter('.').length < 2) {
        trimmed + "0".repeat(2 - trimmed.substringAfter('.').length)
    } else {
        trimmed
    }
}

/** Review rows for the L-BTC UTXOs a preview spends. */
private fun liquidReviewInputLines(
    inputs: List<LiquidInputInfo>,
    useSats: Boolean,
    privacyMode: Boolean,
): List<ReviewInputLine> =
    inputs.map { input ->
        ReviewInputLine(
            outpoint = input.outpoint,
            amountText =
                input.amount?.let { amount ->
                    if (privacyMode) LIQUID_HIDDEN_AMOUNT else formatLiquidAmount(amount, useSats)
                },
        )
    }

/** Review rows for an asset send, formatting each input in its own asset. */
private fun assetReviewInputLines(
    inputs: List<LiquidInputInfo>,
    useSats: Boolean,
    privacyMode: Boolean,
): List<ReviewInputLine> =
    inputs.map { input ->
        ReviewInputLine(
            outpoint = input.outpoint,
            amountText =
                input.amount?.let { amount ->
                    val assetId = input.assetId
                    when {
                        privacyMode -> LIQUID_HIDDEN_AMOUNT
                        assetId == null || LiquidAsset.isPolicyAsset(assetId) ->
                            formatLiquidAmount(amount, useSats)
                        else -> {
                            val inputAsset = LiquidAsset.resolve(assetId)
                            "${formatLiquidAssetValue(amount, inputAsset)} ${inputAsset.ticker}"
                        }
                    }
                },
        )
    }
