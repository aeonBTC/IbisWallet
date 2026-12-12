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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.DryRunResult
import github.aeonbtc.ibiswallet.data.model.FeeEstimates
import github.aeonbtc.ibiswallet.data.model.FeeEstimationResult
import github.aeonbtc.ibiswallet.data.model.SparkOnchainFeeQuote
import github.aeonbtc.ibiswallet.data.model.SparkOnchainFeeSpeed
import github.aeonbtc.ibiswallet.data.model.SparkReceiveKind
import github.aeonbtc.ibiswallet.data.model.SparkReceiveState
import github.aeonbtc.ibiswallet.data.model.SparkSendState
import github.aeonbtc.ibiswallet.data.model.SparkWalletState
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.ElectrumConnectionBanner
import github.aeonbtc.ibiswallet.ui.components.ExpandableSectionHeader
import github.aeonbtc.ibiswallet.ui.components.FeeRateOption
import github.aeonbtc.ibiswallet.ui.components.FeeRateSection
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisFieldDefaults
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.QrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.ScrollableDialogSurface
import github.aeonbtc.ibiswallet.ui.components.SwapLimitsRow
import github.aeonbtc.ibiswallet.ui.components.AdvancedToggleRow
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.SparkPurple
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TextTertiary
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private val Layer1Accent = Color(0xFFCD7F32)
private const val HIDDEN = "****"

// Breez Spark 0.27 has no on-chain transfer min/max call. Deposits/withdrawals
// are rejected below the destination dust floor, so surface that as the bound.
private const val SPARK_DUST_LIMIT_SATS = 546L

private sealed interface SparkTransferReview {
    val amountSats: Long
    val destinationAddress: String

    data class Deposit(
        override val amountSats: Long,
        override val destinationAddress: String,
        val dryRun: DryRunResult,
        val isMaxSend: Boolean,
        val fundingFeeRate: Double,
        val selectedUtxos: List<UtxoInfo> = emptyList(),
    ) : SparkTransferReview

    data class Withdrawal(
        override val amountSats: Long,
        override val destinationAddress: String,
        val preview: SparkSendState.Preview,
        val requestedAmountSats: Long?,
        val feeSpeed: SparkOnchainFeeSpeed,
        val isMaxSend: Boolean,
    ) : SparkTransferReview
}

@Composable
fun SparkTransferScreen(
    sparkState: SparkWalletState,
    receiveState: SparkReceiveState,
    layer1Address: String?,
    denomination: String,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
    layer1BalanceSats: Long,
    layer1Utxos: List<UtxoInfo> = emptyList(),
    spendUnconfirmed: Boolean = true,
    requireCoinControl: Boolean = false,
    feeEstimationState: FeeEstimationResult,
    minFeeRate: Double,
    onRefreshBitcoinFees: () -> Unit,
    onLoadSparkRecommendedFeeEstimates: suspend () -> FeeEstimates?,
    onGenerateSparkDeposit: () -> Unit,
    onGenerateLayer1Address: () -> Unit,
    onPreviewLayer1ToSpark: suspend (String, Long, Double, Boolean, List<UtxoInfo>?) -> DryRunResult?,
    onExecuteLayer1ToSpark: suspend (String, Long, Double, Boolean, List<UtxoInfo>?, Long?, String?) -> Unit,
    onPreviewSparkToLayer1: suspend (String, Long, SparkOnchainFeeSpeed, Boolean) -> SparkSendState.Preview,
    onLoadSparkWithdrawalFeeQuotes: suspend (String, Long, Boolean) -> List<SparkOnchainFeeQuote>,
    onExecuteSparkToLayer1: suspend (String, Long?, SparkOnchainFeeSpeed, Boolean, String?) -> Unit,
    onResetSparkSend: () -> Unit,
    onToggleDenomination: () -> Unit,
    isElectrumConnected: Boolean = false,
    isElectrumConnecting: Boolean = false,
    electrumBannerDismissed: Boolean = false,
    hasElectrumServerConfigured: Boolean = false,
    onConnectElectrumServer: () -> Unit = {},
    onOpenElectrumServerSettings: () -> Unit = {},
    onDismissElectrumBanner: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val useSats = denomination == SecureStorage.DENOMINATION_SATS
    var selectedDirection by rememberSaveable { mutableIntStateOf(0) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var isUsdMode by rememberSaveable { mutableStateOf(false) }
    var isMaxMode by rememberSaveable { mutableStateOf(false) }
    var isPreparingReview by remember { mutableStateOf(false) }
    var isExecutingReview by remember { mutableStateOf(false) }
    var reviewError by remember { mutableStateOf<String?>(null) }
    var reviewState by remember { mutableStateOf<SparkTransferReview?>(null) }
    var showCustomDestinationQrScanner by rememberSaveable { mutableStateOf(false) }
    var showAdvancedOptions by rememberSaveable { mutableStateOf(false) }
    var showLabelField by rememberSaveable { mutableStateOf(false) }
    var labelText by rememberSaveable { mutableStateOf("") }
    var useCustomDestination by rememberSaveable { mutableStateOf(false) }
    var customDestination by rememberSaveable { mutableStateOf("") }
    var useCustomFundingFeeRate by rememberSaveable { mutableStateOf(false) }
    var customFundingFeeRateInput by rememberSaveable { mutableStateOf("") }
    var customFundingFeeRate by rememberSaveable { mutableDoubleStateOf(minFeeRate) }
    var customFundingFeeOptionName by rememberSaveable { mutableStateOf(FeeRateOption.HALF_HOUR.name) }
    var sparkRecommendedFeeEstimates by remember { mutableStateOf<FeeEstimates?>(null) }
    var useCustomWithdrawalFeeSpeed by rememberSaveable { mutableStateOf(false) }
    var withdrawalFeeSpeed by rememberSaveable { mutableStateOf(SparkOnchainFeeSpeed.FAST) }
    var withdrawalFeeQuotes by remember { mutableStateOf<List<SparkOnchainFeeQuote>>(emptyList()) }
    var withdrawalFeeQuotesLoading by remember { mutableStateOf(false) }
    var showCoinControl by rememberSaveable { mutableStateOf(false) }
    val selectedFundingUtxos = remember { mutableStateListOf<UtxoInfo>() }
    val advancedOptionsBringIntoViewRequester = remember { BringIntoViewRequester() }
    val customDestinationBringIntoViewRequester = remember { BringIntoViewRequester() }
    val customFeeBringIntoViewRequester = remember { BringIntoViewRequester() }
    val labelBringIntoViewRequester = remember { BringIntoViewRequester() }

    val isLayer1ToSpark = selectedDirection == 0
    val txLabel = labelText.trim().takeIf { showLabelField && it.isNotBlank() }
    val spendableBitcoinUtxos =
        remember(layer1Utxos, spendUnconfirmed) {
            layer1Utxos.filter { !it.isFrozen && (spendUnconfirmed || it.isConfirmed) }
        }
    LaunchedEffect(spendableBitcoinUtxos) {
        reconcileCoinControlSelection(selectedFundingUtxos, spendableBitcoinUtxos)
    }
    LaunchedEffect(isLayer1ToSpark) {
        if (!isLayer1ToSpark) {
            showCoinControl = false
            selectedFundingUtxos.clear()
        }
    }
    val selectedFundingSnapshot = selectedFundingUtxos.toList()
    val layer1AvailableBalance =
        if (selectedFundingSnapshot.isNotEmpty()) {
            selectedFundingSnapshot.sumOf { it.amountSats.toLong() }
        } else {
            spendableBitcoinUtxos.sumOf { it.amountSats.toLong() }.takeIf { it > 0L }
                ?: layer1BalanceSats
        }

    val layer1Label = stringResource(R.string.loc_b67a01a5)
    val layer2Label = stringResource(R.string.loc_2f73501f)
    val fromLayerLabel = if (isLayer1ToSpark) layer1Label else layer2Label
    val toLayerLabel = if (isLayer1ToSpark) layer2Label else layer1Label
    val sparkDepositAddressLabel = stringResource(R.string.spark_transfer_spark_deposit_address)
    val invalidBitcoinAddressLabel = stringResource(R.string.loc_04536bb4)
    val destinationOverrideHint = stringResource(R.string.loc_955fce50)
    val enterDestinationAddressLabel = stringResource(R.string.spark_transfer_enter_destination_address)
    val customFeeRateLabel = stringResource(R.string.spark_transfer_custom_fee_rate)
    val enterFeeRateLabel = stringResource(R.string.spark_transfer_enter_fee_rate)
    val enterValidFeeRateLabel = stringResource(R.string.loc_857c8623)
    val enterFeeRateAboveZeroLabel = stringResource(R.string.loc_f2b5f4d4)
    val unableToPrepareSwapLabel = stringResource(R.string.swap_unable_to_prepare)
    val sparkDepositAddressNotReadyLabel = stringResource(R.string.spark_deposit_address_not_ready)
    val layer1AddressNotReadyLabel = stringResource(R.string.layer1_address_not_ready)
    val fromLabel = if (isLayer1ToSpark) "Bitcoin" else "Spark"
    val toLabel = if (isLayer1ToSpark) "Spark" else "Bitcoin"
    val fromColor = if (isLayer1ToSpark) Layer1Accent else SparkPurple
    val toColor = if (isLayer1ToSpark) SparkPurple else Layer1Accent
    val availableBalance = if (isLayer1ToSpark) layer1AvailableBalance else sparkState.balanceSats
    val amountSats =
        remember(amountInput, useSats, isUsdMode, btcPrice, isMaxMode, availableBalance) {
            when {
                isMaxMode -> availableBalance.takeIf { it > 0 }
                amountInput.isBlank() -> null
                isUsdMode && btcPrice != null && btcPrice > 0 ->
                    amountInput.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                        kotlin.math.round((it / btcPrice) * 100_000_000.0).toLong()
                    }
                useSats -> amountInput.trim().toLongOrNull()?.takeIf { it > 0 }
                else ->
                    amountInput.toDoubleOrNull()?.takeIf { it > 0 }?.let {
                        kotlin.math.round(it * 100_000_000.0).toLong()
                    }
            }
        }
    val sparkDepositAddress =
        (receiveState as? SparkReceiveState.Ready)
            ?.takeIf { it.kind == SparkReceiveKind.BITCOIN_ADDRESS }
            ?.paymentRequest
    val parsedCustomDestination =
        remember(customDestination, useCustomDestination) {
            customDestination
                .trim()
                .takeIf { useCustomDestination && it.isNotEmpty() }
                ?.let(::parseSendRecipient)
        }
    val resolvedCustomDestination =
        when (val parsed = parsedCustomDestination) {
            is ParsedSendRecipient.Bitcoin -> parsed.address
            else -> customDestination.trim().takeIf { useCustomDestination && it.isNotEmpty() }
        }
    val destinationAddress =
        resolvedCustomDestination
            ?: if (isLayer1ToSpark) sparkDepositAddress else layer1Address
    val isCustomDestinationMissing = useCustomDestination && customDestination.isBlank()
    val destinationValidationError =
        when (val parsed = parsedCustomDestination) {
            null -> null
            is ParsedSendRecipient.Bitcoin -> null
            is ParsedSendRecipient.Unknown -> parsed.errorMessage
            else -> invalidBitcoinAddressLabel
        }
    val customFundingFeeOption =
        remember(customFundingFeeOptionName) {
            runCatching { FeeRateOption.valueOf(customFundingFeeOptionName) }.getOrDefault(FeeRateOption.HALF_HOUR)
        }
    val defaultFundingFeeRate =
        ((feeEstimationState as? FeeEstimationResult.Success)?.estimates?.halfHourFee
            ?: sparkRecommendedFeeEstimates?.halfHourFee
            ?: minFeeRate)
            .coerceAtLeast(minFeeRate)
    val effectiveFeeEstimationState =
        sparkRecommendedFeeEstimates?.let { FeeEstimationResult.Success(it) } ?: feeEstimationState
    val fundingFeeRateValidationError =
        when {
            !useCustomFundingFeeRate || !isLayer1ToSpark -> null
            customFundingFeeOption != FeeRateOption.CUSTOM -> null
            customFundingFeeRateInput.isBlank() -> enterFeeRateLabel
            customFundingFeeRateInput.toDoubleOrNull() == null -> enterValidFeeRateLabel
            customFundingFeeRateInput.toDoubleOrNull()!! <= 0.0 -> enterFeeRateAboveZeroLabel
            else -> null
        }
    val fundingFeeRate =
        if (isLayer1ToSpark && useCustomFundingFeeRate) {
            customFundingFeeRate
        } else {
            defaultFundingFeeRate
        }
    // Swaps in both directions settle on Layer 1, so Electrum must be connected
    val belowMinSpark = amountSats != null && amountSats < SPARK_DUST_LIMIT_SATS
    val canPrepareReview =
        isElectrumConnected &&
            !isPreparingReview &&
            !isExecutingReview &&
            amountSats != null &&
            !belowMinSpark &&
            !isCustomDestinationMissing &&
            destinationValidationError == null &&
            fundingFeeRateValidationError == null

    // Keep displayed max amount in sync with selection / fee rate (exact max comes from dry-run).
    LaunchedEffect(isMaxMode, availableBalance, fundingFeeRate, isLayer1ToSpark, useSats) {
        if (!isMaxMode) return@LaunchedEffect
        val roughMaxSats =
            if (isLayer1ToSpark) {
                maxOf(0L, availableBalance - kotlin.math.ceil(fundingFeeRate * 150.0).toLong())
            } else {
                availableBalance
            }
        amountInput =
            if (useSats) {
                roughMaxSats.toString()
            } else {
                formatBtcInput(roughMaxSats)
            }
    }

    LaunchedEffect(showAdvancedOptions) {
        if (showAdvancedOptions) {
            delay(100.milliseconds)
            advancedOptionsBringIntoViewRequester.bringIntoView()
        }
    }

    LaunchedEffect(useCustomDestination) {
        if (useCustomDestination) {
            delay(100.milliseconds)
            customDestinationBringIntoViewRequester.bringIntoView()
        }
    }

    LaunchedEffect(useCustomFundingFeeRate) {
        if (useCustomFundingFeeRate) {
            delay(100.milliseconds)
            customFeeBringIntoViewRequester.bringIntoView()
        }
    }

    LaunchedEffect(isLayer1ToSpark, destinationAddress, amountSats, isMaxMode, useCustomWithdrawalFeeSpeed) {
        if (
            !isLayer1ToSpark &&
            useCustomWithdrawalFeeSpeed &&
            !destinationAddress.isNullOrBlank() &&
            amountSats != null &&
            amountSats > 0L
        ) {
            // Debounce amount edits; keep last quotes until the fresh SDK response arrives.
            delay(350.milliseconds)
            withdrawalFeeQuotesLoading = true
            val quotes =
                runCatching {
                    onLoadSparkWithdrawalFeeQuotes(destinationAddress, amountSats, isMaxMode)
                }.getOrNull()
            if (quotes != null) {
                withdrawalFeeQuotes = quotes
            }
            withdrawalFeeQuotesLoading = false
        } else if (isLayer1ToSpark || !useCustomWithdrawalFeeSpeed) {
            withdrawalFeeQuotesLoading = false
            withdrawalFeeQuotes = emptyList()
        }
    }

    LaunchedEffect(feeEstimationState, isLayer1ToSpark) {
        if (isLayer1ToSpark && feeEstimationState !is FeeEstimationResult.Success) {
            sparkRecommendedFeeEstimates =
                runCatching {
                    onLoadSparkRecommendedFeeEstimates()
                }.getOrNull()
        }
    }

    LaunchedEffect(defaultFundingFeeRate, useCustomFundingFeeRate) {
        if (!useCustomFundingFeeRate) {
            customFundingFeeRate = defaultFundingFeeRate
        }
    }

    LaunchedEffect(sparkDepositAddress, receiveState) {
        if (sparkDepositAddress == null && receiveState !is SparkReceiveState.Loading) {
            onGenerateSparkDeposit()
        }
    }

    LaunchedEffect(layer1Address) {
        if (layer1Address.isNullOrBlank()) {
            onGenerateLayer1Address()
        }
    }

    if (showCustomDestinationQrScanner) {
        QrScannerDialog(
            onCodeScanned = { code ->
                showCustomDestinationQrScanner = false
                customDestination =
                    when (val parsed = parseSendRecipient(code.trim(), context)) {
                        is ParsedSendRecipient.Bitcoin -> parsed.address
                        else -> code.trim()
                    }
                reviewError = null
            },
            onDismiss = { showCustomDestinationQrScanner = false },
        )
    }

    if (showCoinControl && isLayer1ToSpark) {
        CoinControlDialog(
            utxos = spendableBitcoinUtxos,
            selectedUtxos = selectedFundingSnapshot,
            useSats = useSats,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            spendUnconfirmed = spendUnconfirmed,
            onUtxoToggle = { utxo ->
                toggleCoinControlSelection(selectedFundingUtxos, utxo)
                // Keep max mode; amount refreshes from the new selection via LaunchedEffect.
            },
            onSelectAll = {
                selectedFundingUtxos.clear()
                selectedFundingUtxos.addAll(spendableBitcoinUtxos)
            },
            onClearAll = {
                selectedFundingUtxos.clear()
            },
            onDismiss = { showCoinControl = false },
        )
    }

    reviewState?.let { review ->
        SparkTransferReviewDialog(
            review = review,
            useSats = useSats,
            btcPrice = btcPrice,
            fiatCurrency = fiatCurrency,
            privacyMode = privacyMode,
            isExecuting = isExecutingReview,
            onConfirm = {
                // Synchronous guard like the quote button - the dialog's
                // confirm enables on !isExecuting, which only flips inside
                // the launched coroutine.
                if (isExecutingReview) return@SparkTransferReviewDialog
                isExecutingReview = true
                scope.launch {
                    reviewError = null
                    try {
                        when (review) {
                            is SparkTransferReview.Deposit ->
                                onExecuteLayer1ToSpark(
                                    review.destinationAddress,
                                    review.amountSats,
                                    review.fundingFeeRate,
                                    // Lock the reviewed dry-run amount/fee (Liquid swap policy).
                                    false,
                                    review.selectedUtxos.takeIf { it.isNotEmpty() },
                                    review.dryRun.feeSats.takeIf { it > 0L },
                                    txLabel,
                                )
                            is SparkTransferReview.Withdrawal ->
                                onExecuteSparkToLayer1(
                                    review.destinationAddress,
                                    review.requestedAmountSats,
                                    review.feeSpeed,
                                    review.isMaxSend,
                                    txLabel,
                                )
                        }
                        reviewState = null
                        amountInput = ""
                        isMaxMode = false
                        isUsdMode = false
                        labelText = ""
                        showLabelField = false
                        onResetSparkSend()
                    } catch (e: Exception) {
                        reviewError = e.message ?: resources.getString(R.string.spark_transfer_failed)
                    } finally {
                        isExecutingReview = false
                    }
                }
            },
            onDismiss = {
                if (!isExecutingReview) {
                    reviewState = null
                    reviewError = null
                    onResetSparkSend()
                }
            },
            errorMessage = reviewError,
        )
    }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        // Layer 1 Electrum is required to fund or settle Spark swaps
        if (!isElectrumConnected && !isElectrumConnecting && !electrumBannerDismissed) {
            ElectrumConnectionBanner(
                isConnecting = false,
                hasServerConfigured = hasElectrumServerConfigured,
                onConnect = onConnectElectrumServer,
                onOpenServerSettings = onOpenElectrumServerSettings,
                onWorkOffline = onDismissElectrumBanner,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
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
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        modifier = Modifier.weight(1f),
                        text = stringResource(R.string.loc_f0100030),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    val coinControlActive = isLayer1ToSpark && selectedFundingSnapshot.isNotEmpty()
                    val hasFundingUtxos = isLayer1ToSpark && spendableBitcoinUtxos.isNotEmpty()
                    Card(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    enabled =
                                        hasFundingUtxos &&
                                            !isPreparingReview &&
                                            !isExecutingReview,
                                ) {
                                    showCoinControl = true
                                },
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            CardDefaults.cardColors(
                                containerColor =
                                    if (coinControlActive) {
                                        fromColor.copy(alpha = 0.15f)
                                    } else {
                                        DarkSurface
                                    },
                            ),
                        border = BorderStroke(1.dp, if (coinControlActive) fromColor else BorderColor),
                    ) {
                        Text(
                            text =
                                if (coinControlActive) {
                                    stringResource(
                                        R.string.swap_coin_control_utxo_badge_format,
                                        selectedFundingSnapshot.size,
                                    )
                                } else {
                                    stringResource(R.string.loc_abb2f6d2)
                                },
                            style = MaterialTheme.typography.labelMedium,
                            color =
                                when {
                                    coinControlActive -> fromColor
                                    hasFundingUtxos -> TextSecondary
                                    else -> TextSecondary.copy(alpha = 0.5f)
                                },
                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LayerDirectionCard(
                        label = stringResource(R.string.loc_19280e4e),
                        layer = fromLayerLabel,
                        asset = fromLabel,
                        accent = fromColor,
                        modifier = Modifier.weight(1f),
                    ) {
                        selectedDirection = 1 - selectedDirection
                        isMaxMode = false
                        customDestination = ""
                        useCustomDestination = false
                        reviewError = null
                    }
                    IconButton(
                        onClick = {
                            selectedDirection = 1 - selectedDirection
                            isMaxMode = false
                            customDestination = ""
                            useCustomDestination = false
                            reviewError = null
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SparkPurple.copy(alpha = 0.22f)),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.loc_979d5904),
                            tint = toColor,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    LayerDirectionCard(
                        label = stringResource(R.string.loc_4203f666),
                        layer = toLayerLabel,
                        asset = toLabel,
                        accent = toColor,
                        modifier = Modifier.weight(1f),
                    ) {
                        selectedDirection = 1 - selectedDirection
                        isMaxMode = false
                        reviewError = null
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                SwapLimitsRow(
                    minText =
                        if (privacyMode) {
                            HIDDEN
                        } else {
                            formatAmount(SPARK_DUST_LIMIT_SATS.toULong(), useSats, includeUnit = true)
                        },
                    maxText = stringResource(R.string.common_none),
                    minHighlighted = belowMinSpark,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AmountLabel(
                        useSats = useSats,
                        isUsdMode = isUsdMode,
                        fiatCurrency = fiatCurrency,
                        onToggleDenomination = onToggleDenomination,
                    )
                    if (btcPrice != null && btcPrice > 0) {
                        Card(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (amountInput.isNotEmpty() && amountSats != null) {
                                        amountInput = if (!isUsdMode) {
                                            val usdValue = (amountSats / 100_000_000.0) * btcPrice
                                            String.format(Locale.US, "%.2f", usdValue)
                                        } else if (useSats) {
                                            amountSats.toString()
                                        } else {
                                            formatBtcInput(amountSats)
                                        }
                                    }
                                    isUsdMode = !isUsdMode
                                    isMaxMode = false
                                },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isUsdMode) SparkPurple.copy(alpha = 0.15f) else DarkSurface,
                            ),
                            border = BorderStroke(1.dp, if (isUsdMode) SparkPurple else BorderColor),
                        ) {
                            Text(
                                text = fiatCurrency,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isUsdMode) SparkPurple else TextSecondary,
                                modifier = Modifier.padding(IbisSpacing.RowCompact),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val conversionText =
                    if (amountInput.isNotEmpty() && amountSats != null && amountSats > 0 && btcPrice != null && btcPrice > 0) {
                        if (privacyMode) {
                            "≈ $HIDDEN"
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
                    enabled = !isPreparingReview && !isExecutingReview,
                    onValueChange = { new ->
                        isMaxMode = false
                        reviewError = null
                        amountInput =
                            when {
                                isUsdMode -> new.takeIf { it.isEmpty() || it.matches(AmountInputPatterns.TWO_DECIMAL_REGEX) } ?: amountInput
                                useSats -> new.filter { it.isDigit() }
                                else -> new.takeIf { it.isEmpty() || it.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX) } ?: amountInput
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
                            color = TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    suffix = if (conversionText != null) {
                        {
                            Text(
                                text = conversionText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = SparkPurple,
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (useSats && !isUsdMode) KeyboardType.Number else KeyboardType.Decimal,
                    ),
                    singleLine = true,
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = if (isMaxMode) SparkPurple else BorderColor,
                        unfocusedBorderColor = if (isMaxMode) SparkPurple else BorderColor,
                        cursorColor = SparkPurple,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.loc_c624cde4),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text =
                            if (privacyMode) {
                                HIDDEN
                            } else {
                                formatAmount(availableBalance.toULong(), useSats, includeUnit = true)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = fromColor,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Card(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = availableBalance > 0 && !isPreparingReview && !isExecutingReview) {
                                if (isMaxMode) {
                                    isMaxMode = false
                                    amountInput = ""
                                } else {
                                    isMaxMode = true
                                    isUsdMode = false
                                    // Rough fee reserve for display; dry-run resolves exact max.
                                    val roughMaxSats =
                                        if (isLayer1ToSpark) {
                                            maxOf(
                                                0L,
                                                availableBalance -
                                                    kotlin.math.ceil(fundingFeeRate * 150.0).toLong(),
                                            )
                                        } else {
                                            availableBalance
                                        }
                                    amountInput =
                                        if (useSats) {
                                            roughMaxSats.toString()
                                        } else {
                                            formatBtcInput(roughMaxSats)
                                        }
                                }
                            },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isMaxMode) SparkPurple.copy(alpha = 0.15f) else DarkSurface,
                        ),
                        border = BorderStroke(1.dp, if (isMaxMode) SparkPurple else BorderColor),
                    ) {
                        Text(
                            text = stringResource(R.string.loc_a53b6469),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isMaxMode) SparkPurple else TextSecondary,
                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                        )
                    }
                }

                if (reviewError != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = reviewError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                ExpandableSectionHeader(
                    text = stringResource(R.string.loc_20a1d916),
                    expanded = showAdvancedOptions,
                    enabled = !isPreparingReview && !isExecutingReview,
                    onClick = { showAdvancedOptions = !showAdvancedOptions },
                    content = {
                        AnimatedVisibility(
                            visible = showAdvancedOptions,
                            enter = expandVertically(),
                            exit = shrinkVertically(),
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .bringIntoViewRequester(advancedOptionsBringIntoViewRequester)
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                            ) {
                                AdvancedToggleRow(
                                    label = stringResource(R.string.loc_ee7df965),
                                    checked = useCustomDestination,
                                    enabled = !isPreparingReview && !isExecutingReview,
                                    accentColor = toColor,
                                    onCheckedChange = { enabled ->
                                        useCustomDestination = enabled
                                        if (!enabled) {
                                            customDestination = ""
                                        }
                                        reviewError = null
                                    },
                                )
                                AnimatedVisibility(
                                    visible = useCustomDestination,
                                    enter = expandVertically(),
                                    exit = shrinkVertically(),
                                ) {
                                    Column(modifier = Modifier.bringIntoViewRequester(customDestinationBringIntoViewRequester)) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        IbisTextField(
                                            value = customDestination,
                                            onValueChange = {
                                                customDestination = it.trim()
                                                reviewError = null
                                            },
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp),
                                            enabled = !isPreparingReview && !isExecutingReview,
                                            placeholder = {
                                                Text(
                                                    text = if (isLayer1ToSpark) sparkDepositAddressLabel else stringResource(R.string.loc_a18fd453),
                                                    color = TextTertiary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            trailingIcon = {
                                                ScanPasteIcons(
                                                    onScan = { showCustomDestinationQrScanner = true },
                                                    onPaste = { text ->
                                                        customDestination =
                                                            when (val parsed = parseSendRecipient(text, context)) {
                                                                is ParsedSendRecipient.Bitcoin -> parsed.address
                                                                else -> text
                                                            }
                                                        reviewError = null
                                                    },
                                                    tint = toColor,
                                                    scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                                                    enabled = !isPreparingReview && !isExecutingReview,
                                                )
                                            },
                                            isError = destinationValidationError != null,
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            colors =
                                                OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = if (destinationValidationError != null) ErrorRed else toColor,
                                                    unfocusedBorderColor = if (destinationValidationError != null) ErrorRed else BorderColor,
                                                    cursorColor = toColor,
                                                    focusedTextColor = TextPrimary,
                                                    unfocusedTextColor = TextPrimary,
                                                ),
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = destinationValidationError ?: destinationOverrideHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (destinationValidationError != null) ErrorRed else TextSecondary,
                                            modifier = Modifier.padding(start = 12.dp),
                                        )
                                    }
                                }

                                if (isLayer1ToSpark) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AdvancedToggleRow(
                                        label = customFeeRateLabel,
                                        checked = useCustomFundingFeeRate,
                                        enabled = !isPreparingReview && !isExecutingReview,
                                        accentColor = Layer1Accent,
                                        onCheckedChange = { enabled ->
                                            useCustomFundingFeeRate = enabled
                                            if (!enabled) {
                                                customFundingFeeRateInput = ""
                                                customFundingFeeRate = defaultFundingFeeRate
                                                customFundingFeeOptionName = FeeRateOption.HALF_HOUR.name
                                            }
                                            reviewError = null
                                        },
                                    )
                                    AnimatedVisibility(
                                        visible = useCustomFundingFeeRate,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column(
                                            modifier =
                                                Modifier
                                                    .bringIntoViewRequester(customFeeBringIntoViewRequester)
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, top = 4.dp),
                                        ) {
                                            FeeRateSection(
                                                feeEstimationState = effectiveFeeEstimationState,
                                                currentFeeRate = customFundingFeeRate,
                                                minFeeRate = minFeeRate,
                                                onFeeRateChange = {
                                                    customFundingFeeRate = it
                                                    reviewError = null
                                                },
                                                selectedOption = customFundingFeeOption,
                                                onSelectedOptionChange = {
                                                    customFundingFeeOptionName = it.name
                                                },
                                                customFeeInput = customFundingFeeRateInput.takeIf { it.isNotBlank() },
                                                onCustomFeeInputChange = {
                                                    customFundingFeeRateInput = it.orEmpty()
                                                },
                                                onRefreshFees = onRefreshBitcoinFees,
                                                enabled = !isPreparingReview && !isExecutingReview,
                                            )
                                            fundingFeeRateValidationError?.let { error ->
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = error,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ErrorRed,
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    AdvancedToggleRow(
                                        label = customFeeRateLabel,
                                        checked = useCustomWithdrawalFeeSpeed,
                                        enabled = !isPreparingReview && !isExecutingReview,
                                        accentColor = SparkPurple,
                                        onCheckedChange = { enabled ->
                                            useCustomWithdrawalFeeSpeed = enabled
                                            if (!enabled) {
                                                withdrawalFeeSpeed = SparkOnchainFeeSpeed.FAST
                                                withdrawalFeeQuotes = emptyList()
                                            }
                                            reviewError = null
                                        },
                                    )
                                    AnimatedVisibility(
                                        visible = useCustomWithdrawalFeeSpeed,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        SparkTransferOnchainFeeSpeedSection(
                                            selectedSpeed = withdrawalFeeSpeed,
                                            feeQuotes = withdrawalFeeQuotes,
                                            isLoading = withdrawalFeeQuotesLoading,
                                            privacyMode = privacyMode,
                                            onSpeedSelected = { withdrawalFeeSpeed = it },
                                            enabled = !isPreparingReview && !isExecutingReview,
                                            modifier =
                                                Modifier
                                                    .bringIntoViewRequester(customFeeBringIntoViewRequester)
                                                    .padding(start = 12.dp, top = 4.dp),
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                AdvancedToggleRow(
                                    label = stringResource(R.string.loc_cf667fec),
                                    checked = showLabelField,
                                    enabled = !isPreparingReview && !isExecutingReview,
                                    accentColor = SparkPurple,
                                    onCheckedChange = { enabled ->
                                        showLabelField = enabled
                                        if (!enabled) labelText = ""
                                    },
                                )
                                AnimatedVisibility(
                                    visible = showLabelField,
                                    enter = expandVertically(),
                                    exit = shrinkVertically(),
                                ) {
                                    Column(modifier = Modifier.bringIntoViewRequester(labelBringIntoViewRequester)) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        IbisTextField(
                                            value = labelText,
                                            onValueChange = { labelText = it },
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp),
                                            placeholder = {
                                                Text(
                                                    stringResource(R.string.loc_dde5d7d1),
                                                    color = TextSecondary.copy(alpha = 0.5f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            colors = IbisFieldDefaults.colors(SparkPurple),
                                            enabled = !isPreparingReview && !isExecutingReview,
                                            textStyle = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    },
                )

                // 8dp on both sides of the line: above it after the Advanced row (or its
                // expanded content), below it before the action area.
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))

                IbisPrimaryButton(
                    onClick = {
                        if (amountSats == null || amountSats <= 0L) {
                            reviewError = resources.getString(R.string.ark_enter_amount)
                            return@IbisPrimaryButton
                        }
                        if (isCustomDestinationMissing) {
                            reviewError = enterDestinationAddressLabel
                            return@IbisPrimaryButton
                        }
                        if (destinationValidationError != null) {
                            reviewError = destinationValidationError
                            return@IbisPrimaryButton
                        }
                        if (fundingFeeRateValidationError != null) {
                            reviewError = fundingFeeRateValidationError
                            return@IbisPrimaryButton
                        }
                        if (isLayer1ToSpark && requireCoinControl && selectedFundingSnapshot.isEmpty()) {
                            showCoinControl = true
                            return@IbisPrimaryButton
                        }
                        // Set synchronously (not inside launch) - the button's
                        // enabled state derives from isPreparingReview, and a
                        // double-tap before the first coroutine runs would
                        // otherwise launch two preview coroutines.
                        if (isPreparingReview) return@IbisPrimaryButton
                        isPreparingReview = true
                        scope.launch {
                            reviewError = null
                            try {
                                if (isLayer1ToSpark) {
                                    val address =
                                        destinationAddress
                                            ?: throw IllegalStateException(sparkDepositAddressNotReadyLabel)
                                    val fundingUtxos = selectedFundingSnapshot.takeIf { it.isNotEmpty() }
                                    val dryRun =
                                        onPreviewLayer1ToSpark(
                                            address,
                                            amountSats,
                                            fundingFeeRate,
                                            isMaxMode,
                                            fundingUtxos,
                                        ) ?: throw IllegalStateException(
                                            resources.getString(R.string.spark_transfer_funding_prepare_failed),
                                        )
                                    if (dryRun.isError) {
                                        throw IllegalStateException(
                                            dryRun.error
                                                ?: resources.getString(R.string.spark_transfer_funding_prepare_failed),
                                        )
                                    }
                                    if (isMaxMode && dryRun.recipientAmountSats > 0L) {
                                        amountInput =
                                            if (useSats) {
                                                dryRun.recipientAmountSats.toString()
                                            } else {
                                                formatBtcInput(dryRun.recipientAmountSats)
                                            }
                                    }
                                    reviewState = SparkTransferReview.Deposit(
                                        amountSats = dryRun.recipientAmountSats,
                                        destinationAddress = address,
                                        dryRun = dryRun,
                                        isMaxSend = isMaxMode,
                                        fundingFeeRate = fundingFeeRate,
                                        selectedUtxos = fundingUtxos.orEmpty(),
                                    )
                                } else {
                                    val address =
                                        destinationAddress
                                            ?: throw IllegalStateException(layer1AddressNotReadyLabel)
                                    val preview = onPreviewSparkToLayer1(address, amountSats, withdrawalFeeSpeed, isMaxMode)
                                    reviewState = SparkTransferReview.Withdrawal(
                                        amountSats = preview.amountSats ?: amountSats,
                                        destinationAddress = address,
                                        preview = preview,
                                        requestedAmountSats = amountSats,
                                        feeSpeed = withdrawalFeeSpeed,
                                        isMaxSend = isMaxMode,
                                    )
                                }
                            } catch (e: Exception) {
                                reviewError = e.message ?: unableToPrepareSwapLabel
                            } finally {
                                isPreparingReview = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    enabled = canPrepareReview,
                    accentColor = SparkPurple,
                ) {
                    if (isPreparingReview) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = SparkPurple,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.loc_9a0b9f8e), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SparkTransferOnchainFeeSpeedSection(
    selectedSpeed: SparkOnchainFeeSpeed,
    feeQuotes: List<SparkOnchainFeeQuote>,
    isLoading: Boolean,
    privacyMode: Boolean,
    onSpeedSelected: (SparkOnchainFeeSpeed) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.loc_943c89b7),
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
        ) {
            SparkTransferFeeTargetButton(
                label = pluralStringResource(R.plurals.fee_estimate_approx_blocks, 1, 1),
                feeSats = feeQuotes.firstOrNull { it.speed == SparkOnchainFeeSpeed.FAST }?.feeSats,
                isSelected = selectedSpeed == SparkOnchainFeeSpeed.FAST,
                onClick = { onSpeedSelected(SparkOnchainFeeSpeed.FAST) },
                enabled = enabled,
                isLoading = isLoading,
                privacyMode = privacyMode,
                modifier = Modifier.weight(1f),
            )
            SparkTransferFeeTargetButton(
                label = pluralStringResource(R.plurals.fee_estimate_approx_blocks, 3, 3),
                feeSats = feeQuotes.firstOrNull { it.speed == SparkOnchainFeeSpeed.MEDIUM }?.feeSats,
                isSelected = selectedSpeed == SparkOnchainFeeSpeed.MEDIUM,
                onClick = { onSpeedSelected(SparkOnchainFeeSpeed.MEDIUM) },
                enabled = enabled,
                isLoading = isLoading,
                privacyMode = privacyMode,
                modifier = Modifier.weight(1f),
            )
            SparkTransferFeeTargetButton(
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
private fun SparkTransferFeeTargetButton(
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
                        if (privacyMode) HIDDEN else String.format(Locale.US, "%,d", it)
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

private fun formatBtcInput(amountSats: Long): String =
    String.format(Locale.US, "%.8f", amountSats / 100_000_000.0)
        .trimEnd('0')
        .trimEnd('.')

@Composable
private fun LayerDirectionCard(
    label: String,
    layer: String,
    asset: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, BorderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = IbisText.rowMeta,
                color = TextTertiary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = layer,
                style = IbisText.rowValue,
                color = accent,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = asset,
                style = IbisText.rowSubtitle,
                color = accent.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun SparkTransferReviewDialog(
    review: SparkTransferReview,
    useSats: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
    isExecuting: Boolean,
    errorMessage: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isDeposit = review is SparkTransferReview.Deposit
    val hidden = HIDDEN
    val sendAccent = if (isDeposit) Layer1Accent else SparkPurple
    val receiveAccent = if (isDeposit) SparkPurple else Layer1Accent
    val sendLayerLabel = if (isDeposit) stringResource(R.string.loc_b67a01a5) else stringResource(R.string.loc_2f73501f)
    val receiveLayerLabel = if (isDeposit) stringResource(R.string.loc_2f73501f) else stringResource(R.string.loc_b67a01a5)
    val sparkDepositAddressLabel = stringResource(R.string.spark_transfer_spark_deposit_address)
    val destinationAddressLabel = stringResource(R.string.loc_3083a5d1)
    val sendingSwapLabel = stringResource(R.string.loc_94bea00f)
    val confirmSwapLabel = stringResource(R.string.loc_7a4eb12d)
    val collapseFeesLabel = stringResource(R.string.loc_e607c9c3)
    val expandFeesLabel = stringResource(R.string.loc_cd1ee95d)
    val bitcoinFundingFeeLabel = stringResource(R.string.loc_85a9e0cb)
    val bitcoinWithdrawalFeeLabel = stringResource(R.string.spark_transfer_bitcoin_withdrawal_fee)
    val changeLabel = stringResource(R.string.loc_47fbfb16)
    val totalFeesEstimateLabel = stringResource(R.string.loc_7d9effcf)
    val orderId = review.destinationAddress
    val totalFeeSats =
        when (review) {
            is SparkTransferReview.Deposit -> review.dryRun.feeSats
            is SparkTransferReview.Withdrawal -> review.preview.feeSats ?: 0L
        }
    var addressesExpanded by rememberSaveable(orderId) { mutableStateOf(false) }
    var feesExpanded by rememberSaveable(orderId) { mutableStateOf(false) }
    val addressesBringIntoViewRequester = remember(orderId) { BringIntoViewRequester() }
    val feesBringIntoViewRequester = remember(orderId) { BringIntoViewRequester() }
    val context = LocalContext.current

    LaunchedEffect(addressesExpanded, orderId) {
        if (!addressesExpanded) return@LaunchedEffect
        delay(180.milliseconds)
        addressesBringIntoViewRequester.bringIntoView()
    }

    LaunchedEffect(feesExpanded, orderId) {
        if (!feesExpanded) return@LaunchedEffect
        delay(180.milliseconds)
        feesBringIntoViewRequester.bringIntoView()
    }

    ScrollableDialogSurface(
        onDismissRequest = onDismiss,
        containerColor = DarkCard,
        actions = {
            IbisPrimaryButton(
                onClick = onConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                enabled = !isExecuting,
                accentColor = SparkPurple,
            ) {
                if (isExecuting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = SparkPurple,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (isExecuting) sendingSwapLabel else confirmSwapLabel)
            }
            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = BorderColor)
            Spacer(modifier = Modifier.height(8.dp))
            IbisButton(
                onClick = onDismiss,
                enabled = !isExecuting,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
            }
        },
    ) {
        Text(
            text = stringResource(R.string.loc_75935701),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RouteBadgeSpark(text = "SPARK", accentColor = SparkPurple)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.loc_a9af1b38),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (privacyMode) hidden else formatAmount(review.amountSats.toULong(), useSats, includeUnit = true),
                    style = MaterialTheme.typography.headlineSmall,
                    color = sendAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                reviewUsdText(review.amountSats, btcPrice, fiatCurrency, privacyMode)?.let { usdText ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = usdText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = sendLayerLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = sendAccent,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(),
                        color = BorderColor.copy(alpha = 0.3f),
                    )
                    Text(
                        text = stringResource(R.string.loc_4374aaee),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary,
                        modifier = Modifier
                            .background(DarkSurface)
                            .padding(horizontal = 12.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = receiveLayerLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = receiveAccent,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (privacyMode) hidden else formatAmount(review.amountSats.toULong(), useSats, includeUnit = true),
                    style = MaterialTheme.typography.headlineSmall,
                    color = receiveAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                reviewUsdText(review.amountSats, btcPrice, fiatCurrency, privacyMode)?.let { usdText ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = usdText,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { addressesExpanded = !addressesExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.loc_ed3bf7b5),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = if (addressesExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription =
                            if (addressesExpanded) {
                                stringResource(R.string.loc_0430ad11)
                            } else {
                                stringResource(R.string.loc_afb3fec8)
                            },
                        tint = SparkPurple,
                    )
                }
                AnimatedVisibility(addressesExpanded) {
                    Column(
                        modifier = Modifier
                            .bringIntoViewRequester(addressesBringIntoViewRequester)
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    ) {
                        AddressRowSpark(
                            label = if (isDeposit) sparkDepositAddressLabel else destinationAddressLabel,
                            value = review.destinationAddress,
                            context = context,
                        )
                        if (review is SparkTransferReview.Deposit &&
                            review.dryRun.hasChange &&
                            review.dryRun.changeSats > 0L
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            ReviewRowSpark(
                                label = changeLabel,
                                value =
                                    if (privacyMode) {
                                        hidden
                                    } else {
                                        formatAmount(review.dryRun.changeSats.toULong(), useSats, includeUnit = true)
                                    },
                                valueSubtext =
                                    reviewUsdText(
                                        review.dryRun.changeSats,
                                        btcPrice,
                                        fiatCurrency,
                                        privacyMode,
                                    ),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { feesExpanded = !feesExpanded },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.loc_00a16e52),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!feesExpanded) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (privacyMode) hidden else formatAmount(totalFeeSats.toULong(), useSats, includeUnit = true),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                )
                                reviewUsdText(totalFeeSats, btcPrice, fiatCurrency, privacyMode)?.let {
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextTertiary,
                                        textAlign = TextAlign.End,
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = if (feesExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (feesExpanded) collapseFeesLabel else expandFeesLabel,
                            tint = SparkPurple,
                        )
                    }
                }
                AnimatedVisibility(feesExpanded) {
                    Column(
                        modifier = Modifier
                            .bringIntoViewRequester(feesBringIntoViewRequester)
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                    ) {
                        when (review) {
                            is SparkTransferReview.Deposit -> {
                                FeeRowSpark(
                                    label = bitcoinFundingFeeLabel,
                                    value = if (privacyMode) hidden else formatAmount(review.dryRun.feeSats.toULong(), useSats, includeUnit = true),
                                    subtext = "≈ ${String.format(Locale.US, "%.1f", review.dryRun.effectiveFeeRate)} sat/vB",
                                    valueSubtext = reviewUsdText(review.dryRun.feeSats, btcPrice, fiatCurrency, privacyMode),
                                )
                            }
                            is SparkTransferReview.Withdrawal -> {
                                FeeRowSpark(
                                    label = bitcoinWithdrawalFeeLabel,
                                    value = if (privacyMode) hidden else formatAmount((review.preview.feeSats ?: 0L).toULong(), useSats, includeUnit = true),
                                    subtext = sparkWithdrawalMethodText(review.preview.method, context),
                                    valueSubtext = reviewUsdText(review.preview.feeSats ?: 0L, btcPrice, fiatCurrency, privacyMode),
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = BorderColor.copy(alpha = 0.3f),
                        )
                        ReviewRowSpark(
                            label = totalFeesEstimateLabel,
                            value = if (privacyMode) hidden else formatAmount(totalFeeSats.toULong(), useSats, includeUnit = true),
                            valueSubtext = reviewUsdText(totalFeeSats, btcPrice, fiatCurrency, privacyMode),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ReviewRowSpark(
    label: String,
    value: String,
    valueSubtext: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, color = TextSecondary, modifier = Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            valueSubtext?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

@Composable
private fun RouteBadgeSpark(
    text: String,
    accentColor: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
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
private fun AddressRowSpark(
    label: String,
    value: String,
    context: Context,
) {
    val copyLabelContentDescription = stringResource(R.string.common_copy_with_label, label)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(DarkSurfaceVariant)
                .clickable {
                    SecureClipboard.copyAndScheduleClear(
                        context = context,
                        text = value,
                    )
                },
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = copyLabelContentDescription,
                tint = TextSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun FeeRowSpark(
    label: String,
    value: String,
    subtext: String? = null,
    valueSubtext: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )
            subtext?.let {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = TextPrimary,
            )
            valueSubtext?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

private fun reviewUsdText(
    amountSats: Long,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
): String? {
    if (privacyMode || btcPrice == null || btcPrice <= 0.0) return null
    return formatFiat((amountSats / 100_000_000.0) * btcPrice, fiatCurrency)
}

private fun sparkWithdrawalMethodText(method: String, context: Context): String =
    when {
        method.contains("Bitcoin", ignoreCase = true) ->
            context.getString(R.string.spark_withdrawal_method_onchain)
        method.contains("Bolt", ignoreCase = true) || method.contains("Lightning", ignoreCase = true) ->
            context.getString(R.string.spark_withdrawal_method_lightning)
        method.contains("Spark", ignoreCase = true) ->
            context.getString(R.string.spark_withdrawal_method_spark)
        else -> context.getString(R.string.spark_withdrawal_method_fallback)
    }
