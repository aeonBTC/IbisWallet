
package github.aeonbtc.ibiswallet.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.FeeEstimationResult
import github.aeonbtc.ibiswallet.ui.components.FeeRateSection
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisFieldDefaults
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.ImportQrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.ScrollableAlertDialog
import github.aeonbtc.ibiswallet.ui.components.ScrollableDialogSurface
import github.aeonbtc.ibiswallet.ui.components.SensitiveSeedIme
import github.aeonbtc.ibiswallet.ui.components.TorBrowserErrorDialog
import github.aeonbtc.ibiswallet.ui.components.formatFeeRate
import github.aeonbtc.ibiswallet.ui.components.send.SendReviewValueColumn
import github.aeonbtc.ibiswallet.ui.components.send.abbreviateReviewAddress
import github.aeonbtc.ibiswallet.ui.components.send.reviewUsdSubtext
import github.aeonbtc.ibiswallet.ui.components.sensitiveSeedKeyboardOptions
import github.aeonbtc.ibiswallet.ui.theme.AccentRed
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.startActivityWithTaskFallback
import github.aeonbtc.ibiswallet.viewmodel.SweepState

/** Width reserved inside a single-line secret field for the paste/scan icon pair. */
private const val SECRET_FIELD_ICON_SPACE = 68

/** Mirrors the Layer 1 review's privacy mask. */
private const val HIDDEN_SWEEP_AMOUNT = "****"

@Composable
fun SweepPrivateKeyScreen(
    sweepState: SweepState,
    isConnected: Boolean,
    onScanBalances: (wif: String, destination: String, feeRate: Double) -> Unit,
    onQuoteSweep: (wif: String, destination: String, feeRate: Double) -> Unit,
    onSweep: (wif: String, destination: String, feeRate: Double) -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    isWifValid: (String) -> Boolean,
    isDestinationValid: (String) -> Boolean = { true },
    feeEstimationState: FeeEstimationResult = FeeEstimationResult.Disabled,
    minFeeRate: Double = 1.0,
    onRefreshFees: () -> Unit = {},
    useSats: Boolean = true,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    mempoolUrl: String = "",
    mempoolServer: String? = null,
    privacyMode: Boolean = false,
) {
    var wifKey by remember { mutableStateOf("") }
    var destinationAddress by remember { mutableStateOf("") }
    var feeRate by remember { mutableDoubleStateOf(5.0) }
    var showWifQrScanner by remember { mutableStateOf(false) }
    var showDestQrScanner by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
    var copiedTxid by remember { mutableStateOf<String?>(null) }
    var showTorBrowserError by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Explorer is strictly the user's configured server: it stays hidden when the
    // user has not picked one (getMempoolUrl() is empty while disabled/unset), so
    // the sweep never links to an explorer they did not choose.
    val canOpenExplorer = mempoolUrl.isNotBlank() && mempoolServer != SecureStorage.MEMPOOL_DISABLED

    // Refresh fee estimates when screen opens
    LaunchedEffect(Unit) { onRefreshFees() }

    val isValidWif =
        remember(wifKey) {
            wifKey.isNotBlank() && isWifValid(wifKey.trim())
        }

    val isValidFeeRate = feeRate >= minFeeRate
    val isValidDestination =
        destinationAddress.isNotBlank() && isDestinationValid(destinationAddress.trim())
    val canScan = isValidWif && isConnected && !sweepState.isScanning
    val canSweep =
        sweepState.hasBalance && isValidDestination && isValidFeeRate &&
            !sweepState.isSweeping && !sweepState.isQuoting && !sweepState.isScanning

    // QR scanner dialogs
    if (showWifQrScanner) {
        ImportQrScannerDialog(
            onCodeScanned = { scanned ->
                wifKey = scanned
                showWifQrScanner = false
            },
            onDismiss = { showWifQrScanner = false },
        )
    }
    if (showDestQrScanner) {
        ImportQrScannerDialog(
            onCodeScanned = { scanned ->
                // Strip bitcoin - URI prefix if present
                val addr = scanned.removePrefix("bitcoin:").split("?").first().trim()
                destinationAddress = addr
                showDestQrScanner = false
            },
            onDismiss = { showDestQrScanner = false },
        )
    }

    // Review / confirm sweep dialog - the Layer 1 send review layout and styling,
    // with one "Sweeping:" row per swept address type and no change row.
    if (showReviewDialog && sweepState.hasBalance && !sweepState.isComplete) {
        // Scanning quotes the fee for the then-current destination and rate. If
        // either changed before the review opened, re-quote so the fee rows
        // match what the sweep actually pays.
        LaunchedEffect(Unit) {
            if (sweepState.isQuoteStale(destinationAddress, feeRate) && !sweepState.isQuoting) {
                onQuoteSweep(wifKey.trim(), destinationAddress.trim(), feeRate)
            }
        }
        val amountUnit = if (useSats) "sats" else "BTC"
        val feeRateSubtitle =
            if (sweepState.totalVBytes > 0.0) {
                stringResource(
                    R.string.liquid_fee_rate_vbytes_format,
                    formatFeeRate(feeRate),
                    formatVBytes(sweepState.totalVBytes),
                )
            } else {
                stringResource(R.string.balance_fee_rate_format, formatFeeRate(feeRate))
            }
        val feeKnown = sweepState.hasFeeQuote
        ScrollableDialogSurface(
            onDismissRequest = { if (!sweepState.isSweeping) showReviewDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            containerColor = DarkSurface,
            actions = {
                IbisPrimaryButton(
                    onClick = { onSweep(wifKey.trim(), destinationAddress.trim(), feeRate) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = !sweepState.isSweeping && !sweepState.isQuoting,
                    accentColor = BitcoinOrange,
                ) {
                    if (sweepState.isSweeping) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = BitcoinOrange,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sweep_sweeping),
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
                            text = stringResource(R.string.loc_1900fe56),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))

                IbisButton(
                    onClick = { showReviewDialog = false },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    enabled = !sweepState.isSweeping,
                ) {
                    Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
                }
            },
        ) {
            Text(
                text = stringResource(R.string.loc_f71ec2bd),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Breakdown - the destination sits above the amounts, exactly like the
            // Layer 1 review. Each swept address type replaces its "Sending:" row.
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.loc_eaf579ea),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = destinationAddress,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(BorderColor),
            )

            Spacer(modifier = Modifier.height(16.dp))

            sweepState.scanResults.forEachIndexed { index, result ->
                if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                val grossSats = result.balanceSats
                val netSats =
                    if (feeKnown && grossSats > result.feeSats) grossSats - result.feeSats else grossSats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.send_review_sweeping_label),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                        )
                        Text(
                            text = abbreviateReviewAddress(result.address),
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = FontFamily.Monospace,
                            color = TextSecondary.copy(alpha = 0.7f),
                        )
                    }
                    SendReviewValueColumn(
                        primaryText =
                            if (privacyMode) {
                                HIDDEN_SWEEP_AMOUNT
                            } else {
                                "-${formatAmount(netSats, useSats)} $amountUnit"
                            },
                        color = AccentRed,
                        subtext = reviewUsdSubtext(netSats.toLong(), btcPrice, fiatCurrency, privacyMode),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (sweepState.isQuoting) {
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
                        text = stringResource(R.string.sweep_calculating_fee),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                // Network fee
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
                        Text(
                            text = feeRateSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary.copy(alpha = 0.7f),
                        )
                    }
                    SendReviewValueColumn(
                        primaryText =
                            when {
                                privacyMode && feeKnown -> HIDDEN_SWEEP_AMOUNT
                                feeKnown -> "-${formatAmount(sweepState.totalFeeSats, useSats)} $amountUnit"
                                else -> "-"
                            },
                        color = BitcoinOrange,
                        subtext =
                            if (feeKnown) {
                                reviewUsdSubtext(
                                    sweepState.totalFeeSats.toLong(),
                                    btcPrice,
                                    fiatCurrency,
                                    privacyMode,
                                )
                            } else {
                                null
                            },
                    )
                }

                if (!feeKnown && sweepState.error != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = sweepState.error,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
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

                // Total - amount plus network fee, as in the L1 review.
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
                                HIDDEN_SWEEP_AMOUNT
                            } else {
                                "-${formatAmount(sweepState.totalBalanceSats, useSats)} $amountUnit"
                            },
                        color = AccentRed,
                        subtext =
                            reviewUsdSubtext(
                                sweepState.totalBalanceSats.toLong(),
                                btcPrice,
                                fiatCurrency,
                                privacyMode,
                            ),
                        emphasize = true,
                    )
                }
            }
        }
    }

    // Clear WIF key from memory once sweep completes
    LaunchedEffect(sweepState.isComplete) {
        if (sweepState.isComplete) {
            wifKey = ""
        }
    }

    // Success dialog
    if (sweepState.isComplete) {
        ScrollableAlertDialog(
            onDismissRequest = { },
            containerColor = DarkCard,
            title = {
                Text(
                    stringResource(R.string.loc_e0f93278),
                    color = SuccessGreen,
                    style = MaterialTheme.typography.titleMedium,
                )
            },
            text = {
                Column {
                    Text(
                        pluralStringResource(
                            R.plurals.loc_fe79714b,
                            sweepState.sweepTxids.size,
                            sweepState.sweepTxids.size,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(IbisSpacing.Md))
                    sweepState.sweepTxids.forEachIndexed { index, txid ->
                        if (index > 0) Spacer(modifier = Modifier.height(IbisSpacing.Lg))
                        // Transaction ID copies on tap, with the same colour feedback
                        // as the L1 transaction details; the explorer badge sits under
                        // it, left-aligned, so it never hangs off the right edge.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = txid,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (copiedTxid == txid) BitcoinOrange else TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier.clickable {
                                            SecureClipboard.copyAndScheduleClear(context, txid)
                                            copiedTxid = txid
                                        },
                                )
                                if (canOpenExplorer) {
                                    Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                                    SweepExplorerBadge(
                                        tint = BitcoinOrange,
                                        onClick = {
                                            openSweepTxExplorer(
                                                context = context,
                                                mempoolUrl = mempoolUrl,
                                                txid = txid,
                                                onTorBrowserMissing = { showTorBrowserError = true },
                                            )
                                        },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(IbisSpacing.Md))
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(DarkSurfaceVariant)
                                        .clickable {
                                            SecureClipboard.copyAndScheduleClear(context, txid)
                                            copiedTxid = txid
                                        },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.loc_ed8814bc),
                                    tint = if (copiedTxid == txid) BitcoinOrange else TextSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                IbisPrimaryButton(
                    onClick = {
                        onReset()
                        onBack()
                    },
                    modifier = Modifier.widthIn(min = 96.dp).heightIn(min = 40.dp),
                    accentColor = BitcoinOrange,
                ) {
                    Text(stringResource(R.string.loc_b01f4f95))
                }
            },
        )
    }

    if (showTorBrowserError) {
        TorBrowserErrorDialog(onDismiss = { showTorBrowserError = false })
    }

    val privateKeyInputDescription = stringResource(R.string.sweep_private_key_input)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = IbisSpacing.ScreenGutter),
    ) {
        // Header
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = IbisSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                onReset()
                onBack()
            }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.loc_cdfc6e09),
                )
            }
            Spacer(modifier = Modifier.width(IbisSpacing.Md))
            Text(
                text = stringResource(R.string.loc_380cec3b),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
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
                        .padding(IbisSpacing.CardPadding),
            ) {
                // WIF Private Key input
                Text(
                    text = stringResource(R.string.loc_e109877e),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                Box(modifier = Modifier.fillMaxWidth()) {
                    SensitiveSeedIme {
                        IbisTextField(
                            value = wifKey,
                            onValueChange = { wifKey = it },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clearAndSetSemantics {
                                        contentDescription = privateKeyInputDescription
                                    },
                            shape = RoundedCornerShape(8.dp),
                            placeholder = { Text(stringResource(R.string.loc_3a47abe2), color = TextSecondary.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            keyboardOptions = sensitiveSeedKeyboardOptions(KeyboardType.Password),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            // Reserve room so the masked key never runs under the paste/scan icons.
                            trailingIcon = {
                                Spacer(modifier = Modifier.width(SECRET_FIELD_ICON_SPACE.dp))
                            },
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BitcoinOrange,
                                    unfocusedBorderColor = BorderColor,
                                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    cursorColor = BitcoinOrange,
                                ),
                        )
                    }
                    ScanPasteIcons(
                        onScan = { showWifQrScanner = true },
                        onPaste = { text -> wifKey = text },
                        tint = BitcoinOrange,
                        scanContentDescription = stringResource(R.string.sign_scan_qr),
                        modifier =
                            Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = IbisFieldDefaults.IconInset),
                    )
                }

                // WIF validation feedback
                if (wifKey.isNotBlank()) {
                    Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                    Text(
                        text =
                            if (isValidWif) {
                                stringResource(R.string.sweep_wif_valid)
                            } else {
                                stringResource(R.string.sweep_wif_invalid)
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isValidWif) SuccessGreen else ErrorRed,
                    )
                }

                if (sweepState.hasBalance) {
                    Spacer(modifier = Modifier.height(IbisSpacing.Xl))

                    // Funds found - sub-card holding the result and its recheck
                    // action, on the same inset surface as the seed generation card.
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkBackground),
                        border = BorderStroke(1.dp, BorderColor),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(IbisSpacing.Lg),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    stringResource(R.string.loc_085b1404),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SuccessGreen,
                                )
                                Box(
                                    contentAlignment = Alignment.TopEnd,
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(enabled = canScan) {
                                                onScanBalances(wifKey.trim(), destinationAddress.trim(), feeRate)
                                            },
                                ) {
                                    if (sweepState.isScanning) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = TextSecondary,
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = stringResource(R.string.loc_e35ba02b),
                                            tint = if (canScan) BitcoinOrange else TextSecondary.copy(alpha = 0.5f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                            sweepState.scanResults.forEachIndexed { index, result ->
                                if (index > 0) Spacer(modifier = Modifier.height(IbisSpacing.Md))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            result.addressType.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        Text(
                                            result.address.take(16) + "..." + result.address.takeLast(8),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    Text(
                                        "${result.balanceSats} sats",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BitcoinOrange,
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = IbisSpacing.Md),
                                color = BorderColor,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    stringResource(R.string.loc_03eece5a),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    "${sweepState.totalBalanceSats} sats",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BitcoinOrange,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(IbisSpacing.Xl))

                    // Check Balance button
                    IbisPrimaryButton(
                        onClick = { onScanBalances(wifKey.trim(), destinationAddress.trim(), feeRate) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        enabled = canScan,
                        accentColor = BitcoinOrange,
                    ) {
                        if (sweepState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = BitcoinOrange,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = sweepState.scanProgress ?: stringResource(R.string.sweep_scanning),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(stringResource(R.string.loc_e35ba02b))
                        }
                    }
                }
            }
        }

        // Sweep setup - expands once the key is known to hold funds.
        AnimatedVisibility(
            visible = sweepState.hasBalance,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column {
                Spacer(modifier = Modifier.height(IbisSpacing.CardGap))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(IbisSpacing.CardPadding),
                    ) {
                        // Destination Address
                        Text(
                            text = stringResource(R.string.loc_ff3e9c4d),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                        )
                        Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                        IbisTextField(
                            value = destinationAddress,
                            onValueChange = { destinationAddress = it },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            placeholder = { Text(stringResource(R.string.loc_b7fdd705), color = TextSecondary.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
                            singleLine = true,
                            trailingIcon = {
                                ScanPasteIcons(
                                    onScan = { showDestQrScanner = true },
                                    onPaste = { text -> destinationAddress = text.removePrefix("bitcoin:").split("?").first().trim() },
                                    tint = BitcoinOrange,
                                    scanContentDescription = stringResource(R.string.sign_scan_qr),
                                )
                            },
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BitcoinOrange,
                                    unfocusedBorderColor = BorderColor,
                                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    cursorColor = BitcoinOrange,
                                ),
                        )

                        // Destination validation feedback - an unparsable address
                        // would silently block the fee quote, so say so up front.
                        if (destinationAddress.isNotBlank() && !isValidDestination) {
                            Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                            Text(
                                text = stringResource(R.string.loc_04536bb4),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                        }

                        Spacer(modifier = Modifier.height(IbisSpacing.Xl))

                        // Fee Rate
                        FeeRateSection(
                            feeEstimationState = feeEstimationState,
                            currentFeeRate = feeRate,
                            minFeeRate = minFeeRate,
                            onFeeRateChange = { feeRate = it },
                            onRefreshFees = onRefreshFees,
                            enabled = true,
                        )

                        Spacer(modifier = Modifier.height(IbisSpacing.Xl))

                        // Review Sweep button
                        IbisPrimaryButton(
                            onClick = { showReviewDialog = true },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            enabled = canSweep,
                            accentColor = BitcoinOrange,
                        ) {
                            Text(stringResource(R.string.loc_b82175c1))
                        }
                    }
                }
            }
        }

        // Error display
        if (sweepState.error != null) {
            Spacer(modifier = Modifier.height(IbisSpacing.Md))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = ErrorRed.copy(alpha = 0.1f)),
            ) {
                Text(
                    text = sweepState.error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                    modifier = Modifier.padding(IbisSpacing.CardPadding),
                )
            }
        }

        if (!isConnected) {
            Spacer(modifier = Modifier.height(IbisSpacing.Md))
            Text(
                text = stringResource(R.string.loc_4ce2351d),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(IbisSpacing.Xl))
    }
}

/** "Explorer" chip, matching the Layer 1 transaction details badge. */
@Composable
private fun SweepExplorerBadge(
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

/** Opens a sweep transaction in the configured mempool explorer (`.onion` via Tor browser). */
private fun openSweepTxExplorer(
    context: Context,
    mempoolUrl: String,
    txid: String,
    onTorBrowserMissing: () -> Unit,
) {
    val url = "${mempoolUrl.trimEnd('/')}/tx/$txid"
    val isOnionAddress =
        try {
            java.net.URI(mempoolUrl).host?.endsWith(".onion") == true
        } catch (_: Exception) {
            mempoolUrl.endsWith(".onion")
        }

    if (isOnionAddress) {
        val intent =
            Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                setPackage("org.torproject.torbrowser")
            }
        try {
            context.startActivityWithTaskFallback(intent)
        } catch (_: Exception) {
            onTorBrowserMissing()
        }
    } else {
        context.startActivityWithTaskFallback(Intent(Intent.ACTION_VIEW, url.toUri()))
    }
}

