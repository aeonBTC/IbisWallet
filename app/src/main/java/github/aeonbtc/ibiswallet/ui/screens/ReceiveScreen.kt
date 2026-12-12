
package github.aeonbtc.ibiswallet.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.WalletPolicyType
import github.aeonbtc.ibiswallet.data.model.WalletState
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinSessionStatus
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinUiState
import github.aeonbtc.ibiswallet.nfc.NdefHostApduService
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.nfc.NfcShareUiState
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.CompactDropdownField
import github.aeonbtc.ibiswallet.ui.components.DropdownOptionText
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisDropdownMenuItem
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.NfcStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.PayjoinReceiverSessionCard
import github.aeonbtc.ibiswallet.ui.components.ReceiveActionButton
import github.aeonbtc.ibiswallet.ui.components.ReceiveModeTab
import github.aeonbtc.ibiswallet.ui.components.ScrollableAlertDialog
import github.aeonbtc.ibiswallet.ui.components.SecureDialogSideEffect
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.components.TorStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TorPurple
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.SpScanStartPolicy
import github.aeonbtc.ibiswallet.util.generateQrBitmap
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiveScreen(
    walletState: WalletState = WalletState(),
    denomination: String = SecureStorage.DENOMINATION_BTC,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    onGenerateAddress: () -> Unit = {},
    onSaveLabel: (String, String) -> Unit = { _, _ -> },
    onShowAllAddresses: () -> Unit = {},
    onShowAllUtxos: () -> Unit = {},
    onToggleDenomination: () -> Unit = {},
    silentReceivePreferred: Boolean = false,
    onSilentReceiveChange: (Boolean) -> Unit = {},
    silentScanDisclosureAcknowledged: Boolean = true,
    onAcknowledgeSilentScanDisclosure: () -> Unit = {},
    spScanTipHeight: Int? = null,
    spScanMinHeight: Int = 709632,
    onApplySilentScanStartHeight: (Int?) -> Unit = {},
    onOpenServerSettings: () -> Unit = {},
    onRefreshSilentPaymentCapability: () -> Unit = {},
    payjoinEnabled: Boolean = false,
    hasSpendablePayjoinUtxo: Boolean = false,
    payjoinState: PayjoinUiState = PayjoinUiState(),
    payjoinTorEnabled: Boolean = false,
    onPayjoinTorEnabledChange: (Boolean) -> Unit = {},
    torStatus: TorStatus = TorStatus.DISCONNECTED,
    torBootstrapProgress: Int? = null,
    onStartPayjoinReceive: (ULong?, String?) -> Unit = { _, _ -> },
    onCancelPayjoinReceive: (String) -> Unit = {},
    onBroadcastPayjoinFallback: (String) -> Unit = {},
    onConfirmPayjoinSpend: (String) -> Unit = {},
    onDismissPayjoinReceive: () -> Unit = {},
) {
    val context = LocalContext.current
    val copyReceiveToast = stringResource(R.string.loc_b6b10bfe)
    val receiveShareRequestTitle = stringResource(R.string.receive_share_request_title)
    val receiveNoShareAppMessage = stringResource(R.string.receive_no_share_app)
    val labelSavedToast = stringResource(R.string.loc_171555e8)
    val useSats = denomination == SecureStorage.DENOMINATION_SATS
    val showSilentToggle = walletState.canReceiveSilentPayments && !walletState.silentPaymentAddress.isNullOrBlank()
    var showSilentScanDisclosure by remember(walletState.activeWallet?.id) { mutableStateOf(false) }
    val canReceivePayjoin =
        payjoinEnabled &&
            walletState.activeWallet?.isWatchOnly == false &&
            walletState.activeWallet.policyType != WalletPolicyType.MULTISIG
    val activePayjoinSession =
        payjoinState.activeReceiverSession?.takeIf { it.walletId == walletState.activeWallet?.id }
    val isPayjoinSessionActive =
        activePayjoinSession != null && !activePayjoinSession.status.isTerminal

    // Receive mode is a segmented choice (Standard / Silent / Payjoin), not a
    // stack of independent toggles - Silent and Payjoin are mutually exclusive.
    var receiveMode by remember(walletState.activeWallet?.id) {
        mutableStateOf(
            when {
                isPayjoinSessionActive && canReceivePayjoin -> L1ReceiveMode.PAYJOIN
                silentReceivePreferred && showSilentToggle -> L1ReceiveMode.SILENT
                else -> L1ReceiveMode.STANDARD
            },
        )
    }
    val silentMode = receiveMode == L1ReceiveMode.SILENT
    // A live session started elsewhere (e.g. re-entering from Balance) surfaces its tab.
    LaunchedEffect(isPayjoinSessionActive, walletState.activeWallet?.id) {
        if (isPayjoinSessionActive) {
            receiveMode = L1ReceiveMode.PAYJOIN
        }
    }
    // Loud warning when the server cannot scan SP: received funds would not be
    // detected. The address stays visible so a pending receive can still be
    // compared, and its copy/share actions stay available; only the implicit
    // NFC broadcast stays off.
    val silentUnavailable = silentMode && showSilentToggle && walletState.silentPaymentsSupported == false

    // A saved SP preference plus a fresh launch can reach this screen before
    // any sync resolved server.features, leaving the capability unknown (and
    // the warning hidden). Probe on demand whenever the Silent tab is usable,
    // not only after it is selected - switching to a non-SP server resets the
    // capability to null, so returning here must re-resolve it.
    LaunchedEffect(
        showSilentToggle,
        walletState.activeWallet?.id,
        walletState.silentPaymentsSupported,
    ) {
        if (!showSilentToggle || walletState.silentPaymentsSupported != null) return@LaunchedEffect
        // Retry while the connection is still settling; a definitive answer
        // restarts this effect and cancels the loop. Without the retry a probe
        // that ran before the proxy was up would hide the warning for good.
        repeat(3) {
            onRefreshSilentPaymentCapability()
            delay(3_000L)
        }
    }
    val isPayjoinBusy = isPayjoinSessionActive || payjoinState.isCreatingReceiveSession
    val isPayjoinNegotiating =
        activePayjoinSession != null &&
            !activePayjoinSession.status.isTerminal &&
            activePayjoinSession.status != PayjoinSessionStatus.WAITING_FOR_ORIGINAL
    val isSilentModeActive = silentMode && showSilentToggle && !isPayjoinBusy
    // No live payjoin session -> no standard QR under the Payjoin tab. A terminal session
    // keeps its summary card below, but its address must never be shown as a plain
    // bitcoin: QR/NFC payload - that silently downgrades a payjoin to an on-chain send (F6).
    val isPayjoinTerminalSession =
        receiveMode == L1ReceiveMode.PAYJOIN &&
            activePayjoinSession != null &&
            activePayjoinSession.status.isTerminal
    val showPayjoinSetup = receiveMode == L1ReceiveMode.PAYJOIN && !isPayjoinSessionActive
    val displayAddress =
        when {
            receiveMode == L1ReceiveMode.PAYJOIN ->
                activePayjoinSession?.takeIf { !it.status.isTerminal }?.receiveAddress
            isSilentModeActive -> walletState.silentPaymentAddress
            else -> walletState.currentAddress
        }

    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var labelText by remember { mutableStateOf("") }
    var showAmountField by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var isUsdMode by remember { mutableStateOf(false) }
    var showEnlargedQr by remember { mutableStateOf(false) }
    var showLabelField by remember { mutableStateOf(false) }
    var embedLabelInQr by remember(walletState.currentAddress) { mutableStateOf(false) }
    var payjoinTorRouting by remember(walletState.activeWallet?.id, payjoinTorEnabled) {
        mutableStateOf(payjoinTorEnabled)
    }
    // A persisted Tor preference can outlive a cold start, a foreground stop or
    // a failed bootstrap. While the Payjoin tab is open and the preference is
    // on, bring Tor back up instead of leaving it at "Tor will start
    // automatically" forever.
    LaunchedEffect(receiveMode, payjoinTorRouting, torStatus) {
        if (
            receiveMode == L1ReceiveMode.PAYJOIN &&
            payjoinTorRouting &&
            torStatus == TorStatus.DISCONNECTED
        ) {
            onPayjoinTorEnabledChange(true)
        }
    }
    val amountBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showAmountField, "receive_amount")
    val labelBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showLabelField, "receive_label")
    val savedAddressLabel = walletState.currentAddressInfo?.label.orEmpty()

    // Convert amount to sats for URI (handles BTC, sats, and USD input)
    val amountInSats =
        remember(amountText, useSats, isUsdMode, btcPrice) {
            if (amountText.isEmpty()) {
                null
            } else if (isUsdMode && btcPrice != null && btcPrice > 0) {
                // USD input - convert to sats - USD / price * 100_000_000
                amountText.toDoubleOrNull()?.let { usd ->
                    ((usd / btcPrice) * 100_000_000).roundToLong()
                }
            } else if (useSats) {
                amountText.toLongOrNull()
            } else {
                // BTC input - convert to sats
                amountText.toDoubleOrNull()?.let { btc ->
                    (btc * 100_000_000).roundToLong()
                }
            }
        }

    fun startPayjoinSession() {
        val reqAmount = amountInSats?.takeIf { showAmountField && it > 0 }?.toULong()
        val reqLabel = labelText.trim().ifBlank { null }
        onStartPayjoinReceive(reqAmount, reqLabel)
    }

    fun cancelWaitingPayjoinForAmountEdit() {
        if (
            receiveMode == L1ReceiveMode.PAYJOIN &&
            activePayjoinSession?.status == PayjoinSessionStatus.WAITING_FOR_ORIGINAL
        ) {
            onCancelPayjoinReceive(activePayjoinSession.sessionId)
        }
    }

    LaunchedEffect(activePayjoinSession?.sessionId) {
        val sessionAmount =
            activePayjoinSession
                ?.takeIf { !it.status.isTerminal }
                ?.amountSats
        if (sessionAmount != null && amountText.isEmpty()) {
            isUsdMode = false
            showAmountField = true
            amountText =
                if (useSats) {
                    sessionAmount.toString()
                } else {
                    String.format(Locale.US, "%.8f", sessionAmount.toDouble() / 100_000_000.0)
                }
        }
    }

    fun selectReceiveMode(mode: L1ReceiveMode) {
        if (mode == receiveMode) return
        // Leaving Payjoin cancels the live session; leaving Silent persists the
        // preference off so a later Payjoin start is never blocked by it.
        if (receiveMode == L1ReceiveMode.PAYJOIN && isPayjoinSessionActive) {
            onCancelPayjoinReceive(activePayjoinSession.sessionId)
        }
        if (silentMode && mode != L1ReceiveMode.SILENT) {
            onSilentReceiveChange(false)
        }
        receiveMode = mode
        when (mode) {
            L1ReceiveMode.SILENT -> {
                onSilentReceiveChange(true)
                // One-time privacy disclosure - finding your silent payments
                // requires sharing the scan key with the Electrum server.
                if (!silentScanDisclosureAcknowledged) {
                    showSilentScanDisclosure = true
                }
            }
            // Selecting the Payjoin tab never starts a session on its own - a
            // payjoin receive is an explicit user action (New session button).
            L1ReceiveMode.PAYJOIN,
            L1ReceiveMode.STANDARD,
            -> Unit
        }
    }

    // Build the URI/content for QR code
    val qrContent =
        remember(
            displayAddress,
            amountInSats,
            showAmountField,
            labelText,
            showLabelField,
            embedLabelInQr,
            receiveMode,
            isPayjoinSessionActive,
            activePayjoinSession?.pjUri,
        ) {
            if (
                receiveMode == L1ReceiveMode.PAYJOIN &&
                activePayjoinSession != null &&
                !activePayjoinSession.status.isTerminal
            ) {
                activePayjoinSession.pjUri
            } else {
                displayAddress?.let { address ->
                    val bitcoinAmountSats = amountInSats?.takeIf { showAmountField && it > 0 }
                    val label =
                        labelText.trim().takeIf {
                            !silentMode && showLabelField && embedLabelInQr && it.isNotBlank()
                        }
                    if (bitcoinAmountSats != null || label != null) {
                        val params = mutableListOf<String>()
                        bitcoinAmountSats?.let {
                            val btcAmount = it.toDouble() / 100_000_000.0
                            params += "amount=${String.format(Locale.US, "%.8f", btcAmount)}"
                        }
                        label?.let {
                            params += "label=${java.net.URLEncoder.encode(it, "UTF-8")}"
                        }
                        "bitcoin:$address?${params.joinToString("&")}"
                    } else {
                        address
                    }
                }
            }
        }
    val copyReceiveRequest: () -> Unit = {
        qrContent?.let { content ->
            SecureClipboard.copyAndScheduleClear(context, content)
            Toast.makeText(context, copyReceiveToast, Toast.LENGTH_SHORT).show()
        }
    }

    // Drop the previous wallet's QR immediately on switch so a stale address is
    // never shown as the new wallet's.
    LaunchedEffect(walletState.activeWallet?.id) {
        qrBitmap = null
    }

    // Generate QR code when content changes
    LaunchedEffect(qrContent) {
        qrContent?.let { content ->
            qrBitmap =
                withContext(Dispatchers.Default) {
                    generateQrBitmap(content)
                }
        }
    }

    LaunchedEffect(walletState.currentAddress, savedAddressLabel) {
        labelText = savedAddressLabel
        if (savedAddressLabel.isNotBlank()) {
            showLabelField = true
        }
    }

    // NFC broadcasting - set NDEF payload to current address/BIP21 URI while on this screen.
    // Another phone tapping this device will receive the same data as scanning the QR code.
    // Respects the NFC setting in Settings - user can disable broadcasting entirely.
    val mainActivity = context as? MainActivity
    val nfcShareOwner = remember { Any() }
    val nfcAvailable = context.getNfcAvailability().canBroadcast
    val hasNfcSharePayload = nfcAvailable && qrContent != null && !silentUnavailable
    val nfcShareState by NfcRuntimeStatus.shareState.collectAsState()
    DisposableEffect(mainActivity, hasNfcSharePayload) {
        if (mainActivity != null && hasNfcSharePayload) {
            mainActivity.requestPreferredHceService(nfcShareOwner)
        }
        onDispose {
            mainActivity?.releasePreferredHceService(nfcShareOwner)
        }
    }
    val isNfcBroadcasting = hasNfcSharePayload && mainActivity?.isPreferredHceServiceActive == true
    DisposableEffect(hasNfcSharePayload, qrContent) {
        // Never publish an sp1 address the configured server cannot scan:
        // hasNfcSharePayload already excludes silentUnavailable.
        if (hasNfcSharePayload) {
            NdefHostApduService.setNdefPayload(qrContent)
        } else {
            NdefHostApduService.setNdefPayload(null)
        }
        onDispose {
            NdefHostApduService.setNdefPayload(null)
        }
    }

    LaunchedEffect(walletState.isInitialized, walletState.currentAddress) {
        if (walletState.isInitialized && walletState.currentAddress == null) {
            onGenerateAddress()
        }
    }

    // Enlarged QR Code Dialog
    if (showEnlargedQr && qrBitmap != null) {
        Dialog(
            onDismissRequest = { showEnlargedQr = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SecureDialogSideEffect()
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.9f))
                        .clickable { showEnlargedQr = false },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(320.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(16.dp),
                    ) {
                        Image(
                            bitmap = qrBitmap!!.asImageBitmap(),
                            contentDescription = stringResource(R.string.loc_ef73e5ab),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = stringResource(R.string.loc_e1041b50),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // ════════════════════════════════════════════
        // Layer 1 Receive (existing Bitcoin content)
        // ════════════════════════════════════════════
        // QR Code Card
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
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.loc_4126d5db),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isNfcBroadcasting) {
                    val nfcStatusLabel =
                        when (nfcShareState) {
                            NfcShareUiState.Inactive,
                            NfcShareUiState.Ready,
                            -> stringResource(R.string.nfc_status_share_ready)
                            NfcShareUiState.Sharing -> stringResource(R.string.nfc_status_sharing)
                        }
                    val nfcStatusColor =
                        if (nfcShareState == NfcShareUiState.Sharing) {
                            BitcoinOrange
                        } else {
                            SuccessGreen
                        }
                    NfcStatusIndicator(
                        label = nfcStatusLabel,
                        contentDescription = nfcStatusLabel,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                        color = nfcStatusColor,
                    )
                }

                if (showSilentToggle || canReceivePayjoin) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReceiveModeTab(
                            label = stringResource(R.string.receive_mode_standard),
                            selected = receiveMode == L1ReceiveMode.STANDARD,
                            selectedColor = BitcoinOrange,
                            modifier = Modifier.weight(1f),
                            onClick = { selectReceiveMode(L1ReceiveMode.STANDARD) },
                        )
                        if (showSilentToggle) {
                            ReceiveModeTab(
                                label = stringResource(R.string.receive_mode_silent_short),
                                selected = receiveMode == L1ReceiveMode.SILENT,
                                selectedColor = BitcoinOrange,
                                modifier = Modifier.weight(1f),
                                onClick = { selectReceiveMode(L1ReceiveMode.SILENT) },
                            )
                        }
                        if (canReceivePayjoin) {
                            ReceiveModeTab(
                                label = stringResource(R.string.payjoin_label),
                                selected = receiveMode == L1ReceiveMode.PAYJOIN,
                                selectedColor = BitcoinOrange,
                                modifier = Modifier.weight(1f),
                                onClick = { selectReceiveMode(L1ReceiveMode.PAYJOIN) },
                            )
                        }
                    }
                }

                if (silentUnavailable) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.receive_silent_server_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onOpenServerSettings,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.sp_scan_start_open_servers),
                                tint = ErrorRed,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                if (showPayjoinSetup) {
                    // Payjoin tab without a live session: start one here instead of
                    // showing a standard address QR that would not be a payjoin. A
                    // terminal session also lands here - its address must never be
                    // rendered as a plain bitcoin: request (F6).
                    Box(
                        modifier =
                            Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(DarkSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (payjoinState.isCreatingReceiveSession) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    color = BitcoinOrange,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.receive_payjoin_creating),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                )
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(16.dp),
                            ) {
                                val setupError = payjoinState.lastError?.takeIf { it.isNotBlank() }
                                if (isPayjoinTerminalSession) {
                                    Text(
                                        text = stringResource(R.string.receive_payjoin_session_ended),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                } else if (!hasSpendablePayjoinUtxo) {
                                    Text(
                                        text = stringResource(R.string.receive_payjoin_no_utxo_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                } else if (setupError != null) {
                                    Text(
                                        text = setupError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRed,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                } else {
                                    Text(
                                        text = stringResource(R.string.receive_payjoin_start_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                // The session card below the QR area carries the actions for a
                                // finished session - don't duplicate its New session button here.
                                if (!isPayjoinTerminalSession) {
                                    IbisPrimaryButton(
                                        onClick = { startPayjoinSession() },
                                        enabled = hasSpendablePayjoinUtxo && walletState.isInitialized,
                                        accentColor = BitcoinOrange,
                                        modifier = Modifier.heightIn(min = 40.dp),
                                    ) {
                                        Text(stringResource(R.string.receive_payjoin_new_session))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // QR Code - clickable to enlarge
                    Box(
                    modifier =
                        Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .combinedClickable(
                                enabled = displayAddress != null,
                                onClick = { showEnlargedQr = true },
                                onLongClick = copyReceiveRequest,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (qrBitmap != null && displayAddress != null) {
                        Image(
                            bitmap = qrBitmap!!.asImageBitmap(),
                            contentDescription = stringResource(R.string.loc_416323aa),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Text(
                            text =
                                if (walletState.isInitialized) {
                                    stringResource(R.string.loc_da2e3020)
                                } else {
                                    stringResource(R.string.loc_fb85740c)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Address display - chunked every 7 chars. The formatter chooses the
                // line count (2 for short SegWit, 3 for 62-char P2WSH/Taproot), so
                // never cap maxLines here or a multisig address loses its last line.
                Text(
                    text = formatChunkedAddress(displayAddress)
                        .ifBlank { stringResource(R.string.loc_fb85740c) },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 18.sp,
                        lineHeight = 25.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    color =
                        if (displayAddress != null) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            TextSecondary
                        },
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = qrContent != null, onClick = copyReceiveRequest)
                            .padding(horizontal = 8.dp),
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ReceiveActionButton(
                        text = stringResource(R.string.loc_ed8814bc),
                        icon = Icons.Default.ContentCopy,
                        tint = BitcoinOrange,
                        onClick = copyReceiveRequest,
                        enabled = displayAddress != null,
                        iconSize = 17.dp,
                    )
                    ReceiveActionButton(
                        text = stringResource(R.string.loc_53ae02a5),
                        icon = Icons.Default.Refresh,
                        tint = BitcoinOrange,
                        onClick = onGenerateAddress,
                        enabled = walletState.isInitialized && !isSilentModeActive && !isPayjoinBusy,
                        iconSize = 20.dp,
                    )
                    ReceiveActionButton(
                        text = stringResource(R.string.loc_2ec7b25e),
                        icon = Icons.Default.Share,
                        tint = BitcoinOrange,
                        onClick = {
                            qrContent?.let { content ->
                                val shareIntent =
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, content)
                                    }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(
                                            shareIntent,
                                            receiveShareRequestTitle,
                                        ),
                                    )
                                }.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            receiveNoShareAppMessage,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                        },
                        enabled = qrContent != null,
                    )
                }
                }

                if (receiveMode == L1ReceiveMode.PAYJOIN && activePayjoinSession != null) {
                    PayjoinReceiverSessionCard(
                        session = activePayjoinSession,
                        onBroadcastFallback = { onBroadcastPayjoinFallback(activePayjoinSession.sessionId) },
                        onCancelSession = { onCancelPayjoinReceive(activePayjoinSession.sessionId) },
                        onNewSession = { startPayjoinSession() },
                        onDismiss = onDismissPayjoinReceive,
                        onConfirmSpend = { onConfirmPayjoinSpend(activePayjoinSession.sessionId) },
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }

                if (receiveMode == L1ReceiveMode.PAYJOIN && canReceivePayjoin) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val next = !payjoinTorRouting
                                    payjoinTorRouting = next
                                    onPayjoinTorEnabledChange(next)
                                }
                                .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_payjoin_tor_title),
                                style = IbisText.body16,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (payjoinTorRouting) {
                                TorStatusIndicator(
                                    torStatus = torStatus,
                                    modifier = Modifier.padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.Start,
                                    bootstrapProgress = torBootstrapProgress,
                                )
                            }
                        }
                        SquareToggle(
                            checked = payjoinTorRouting,
                            onCheckedChange = { enabled ->
                                payjoinTorRouting = enabled
                                onPayjoinTorEnabledChange(enabled)
                            },
                            checkedColor = TorPurple,
                        )
                    }
                }

                // Optional request details
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showSilentScanDisclosure) {
                        var scanStartUseTip by remember(walletState.activeWallet?.id) {
                            mutableStateOf(true)
                        }
                        var scanStartCustom by remember(walletState.activeWallet?.id) {
                            mutableStateOf("")
                        }
                        var scanStartMenuExpanded by remember { mutableStateOf(false) }
                        val scanSelection =
                            remember(scanStartUseTip, scanStartCustom, spScanTipHeight, spScanMinHeight) {
                                SpScanStartPolicy.resolveSelection(
                                    scanStartUseTip,
                                    scanStartCustom,
                                    spScanMinHeight,
                                    spScanTipHeight,
                                )
                            }
                        val tipLabel =
                            if (spScanTipHeight != null) {
                                stringResource(R.string.sp_scan_start_tip_format, spScanTipHeight)
                            } else {
                                stringResource(R.string.sp_scan_start_tip_option)
                            }
                        ScrollableAlertDialog(
                            onDismissRequest = {
                                showSilentScanDisclosure = false
                                onAcknowledgeSilentScanDisclosure()
                            },
                            containerColor = DarkCard,
                            title = {
                                Text(
                                    stringResource(R.string.receive_silent),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            },
                            text = {
                                Column {
                                    Text(
                                        stringResource(R.string.receive_silent_disclosure_message),
                                        color = TextSecondary,
                                        style = IbisText.rowMeta,
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = stringResource(R.string.sp_scan_start_title),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    ExposedDropdownMenuBox(
                                        expanded = scanStartMenuExpanded,
                                        onExpandedChange = { scanStartMenuExpanded = it },
                                    ) {
                                        CompactDropdownField(
                                            value =
                                                if (scanStartUseTip) {
                                                    tipLabel
                                                } else {
                                                    stringResource(R.string.sp_scan_start_custom_option)
                                                },
                                            expanded = scanStartMenuExpanded,
                                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                                        )
                                        ExposedDropdownMenu(
                                            expanded = scanStartMenuExpanded,
                                            onDismissRequest = { scanStartMenuExpanded = false },
                                            modifier =
                                                Modifier
                                                    .exposedDropdownSize(true)
                                                    .background(DarkSurface),
                                        ) {
                                            IbisDropdownMenuItem(
                                                text = {
                                                    DropdownOptionText(
                                                        title = tipLabel,
                                                        subtitle = "",
                                                        selected = scanStartUseTip,
                                                    )
                                                },
                                                onClick = {
                                                    scanStartUseTip = true
                                                    scanStartMenuExpanded = false
                                                },
                                            )
                                            IbisDropdownMenuItem(
                                                text = {
                                                    DropdownOptionText(
                                                        title = stringResource(R.string.sp_scan_start_custom_option),
                                                        subtitle = "",
                                                        selected = !scanStartUseTip,
                                                    )
                                                },
                                                onClick = {
                                                    scanStartUseTip = false
                                                    scanStartMenuExpanded = false
                                                },
                                            )
                                        }
                                    }
                                    if (!scanStartUseTip) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        IbisTextField(
                                            value = scanStartCustom,
                                            onValueChange = { value ->
                                                if (value.isEmpty() || value.all { it.isDigit() }) {
                                                    scanStartCustom = value
                                                }
                                            },
                                            title = stringResource(R.string.sp_scan_start_custom_hint),
                                            singleLine = true,
                                            isError = scanSelection is SpScanStartPolicy.Selection.Invalid &&
                                                scanStartCustom.isNotBlank(),
                                            supportingText = {
                                                if (scanSelection is SpScanStartPolicy.Selection.Invalid &&
                                                    scanStartCustom.isNotBlank()
                                                ) {
                                                    val beyondTip = spScanTipHeight != null &&
                                                        (scanStartCustom.toIntOrNull() ?: 0) > spScanTipHeight
                                                    Text(
                                                        text =
                                                            if (beyondTip) {
                                                                stringResource(
                                                                    R.string.sp_scan_start_beyond_tip_format,
                                                                    spScanTipHeight,
                                                                )
                                                            } else {
                                                                stringResource(R.string.sp_scan_start_invalid)
                                                            },
                                                        color = ErrorRed,
                                                    )
                                                }
                                            },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            shape = RoundedCornerShape(8.dp),
                                            colors =
                                                OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = BitcoinOrange,
                                                    unfocusedBorderColor = BorderColor,
                                                    cursorColor = BitcoinOrange,
                                                ),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.sp_scan_start_manage_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                                    )
                                }
                            },
                            confirmButton = {
                                IbisPrimaryButton(
                                    onClick = {
                                        showSilentScanDisclosure = false
                                        onAcknowledgeSilentScanDisclosure()
                                        when (scanSelection) {
                                            is SpScanStartPolicy.Selection.Tip ->
                                                onApplySilentScanStartHeight(null)
                                            is SpScanStartPolicy.Selection.Height ->
                                                onApplySilentScanStartHeight(scanSelection.value)
                                            is SpScanStartPolicy.Selection.Invalid -> Unit
                                        }
                                    },
                                    enabled = scanSelection is SpScanStartPolicy.Selection.Tip ||
                                        scanSelection is SpScanStartPolicy.Selection.Height,
                                    modifier = Modifier.widthIn(min = 96.dp).heightIn(min = 40.dp),
                                    accentColor = BitcoinOrange,
                                ) {
                                    Text(stringResource(R.string.receive_silent_disclosure_ok))
                                }
                            },
                        )
                    }
                    // Amount toggle
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !isPayjoinNegotiating) {
                                    showAmountField = !showAmountField
                                    cancelWaitingPayjoinForAmountEdit()
                                }
                                .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_890d7574),
                            style = IbisText.body16,
                            color =
                                if (isPayjoinNegotiating) {
                                    TextSecondary.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                        )
                        SquareToggle(
                            checked = showAmountField,
                            onCheckedChange = {
                                showAmountField = it
                                cancelWaitingPayjoinForAmountEdit()
                            },
                            enabled = !isPayjoinNegotiating,
                        )
                    }

                    // Amount input field (shown when toggled)
                    AnimatedVisibility(visible = showAmountField) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(amountBringIntoViewRequester),
                        ) {
                            // Amount label row with USD toggle
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AmountLabel(
                                    useSats = useSats,
                                    isUsdMode = isUsdMode,
                                    fiatCurrency = fiatCurrency,
                                    onToggleDenomination = onToggleDenomination,
                                )
                                // USD toggle button (only show if price is available)
                                if (btcPrice != null && btcPrice > 0) {
                                    Card(
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = !isPayjoinNegotiating) {
                                                    isUsdMode = !isUsdMode
                                                    amountText = "" // Clear input when switching modes
                                                    cancelWaitingPayjoinForAmountEdit()
                                                },
                                        shape = RoundedCornerShape(8.dp),
                                        colors =
                                            CardDefaults.cardColors(
                                                containerColor =
                                                    if (isUsdMode) {
                                                        BitcoinOrange.copy(
                                                            alpha = 0.15f,
                                                        )
                                                    } else {
                                                        DarkSurface
                                                    },
                                            ),
                                        border = BorderStroke(1.dp, if (isUsdMode) BitcoinOrange else BorderColor),
                                    ) {
                                        Text(
                                            text = fiatCurrency,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isUsdMode) BitcoinOrange else TextSecondary,
                                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                                        )
                                    }
                                }
                            }

                            IbisTextField(
                                value = amountText,
                                onValueChange = { input ->
                                    val prev = amountText
                                    when {
                                        isUsdMode -> {
                                            // USD input - allow decimals up to 2 places
                                            if (input.isEmpty() || input.matches(AmountInputPatterns.TWO_DECIMAL_REGEX)) {
                                                amountText = input
                                            }
                                        }
                                        useSats -> {
                                            amountText = input.filter { c -> c.isDigit() }
                                        }
                                        else -> {
                                            // BTC input - allow decimals up to 8 places
                                            if (input.isEmpty() || input.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX)) {
                                                amountText = input
                                            }
                                        }
                                    }
                                    if (amountText != prev) {
                                        cancelWaitingPayjoinForAmountEdit()
                                    }
                                },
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
                                leadingIcon =
                                    if (isUsdMode) {
                                        { Text(fiatCurrency, color = TextSecondary) }
                                    } else {
                                        null
                                    },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions =
                                    KeyboardOptions(
                                        keyboardType = if (useSats && !isUsdMode) KeyboardType.Number else KeyboardType.Decimal,
                                    ),
                                shape = RoundedCornerShape(8.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BitcoinOrange,
                                        unfocusedBorderColor = BorderColor,
                                        cursorColor = BitcoinOrange,
                                    ),
                                enabled = walletState.currentAddress != null && !isPayjoinNegotiating,
                            )

                            // Show conversion - USD when in BTC/sats mode, BTC/sats when in USD mode
                            if (amountText.isNotEmpty() && amountInSats != null && amountInSats > 0 && btcPrice != null && btcPrice > 0) {
                                val conversionText =
                                    if (privacyMode) {
                                        "≈ ****"
                                    } else if (isUsdMode) {
                                        "≈ ${formatAmount(amountInSats.toULong(), useSats, includeUnit = true)}"
                                    } else {
                                        val usdValue = (amountInSats / 100_000_000.0) * btcPrice
                                        "≈ ${formatFiat(usdValue, fiatCurrency)}"
                                    }
                                Text(
                                    text = conversionText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BitcoinOrange,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }

                    // Label toggle
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !silentMode) { showLabelField = !showLabelField }
                                .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_cf667fec),
                            style = IbisText.body16,
                            color =
                                if (silentMode) {
                                    TextSecondary.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                },
                        )
                        SquareToggle(
                            checked = showLabelField,
                            onCheckedChange = { showLabelField = it },
                            enabled = !silentMode,
                        )
                    }

                    // Label input field (shown when toggled)
                    AnimatedVisibility(visible = showLabelField) {
                        Column(modifier = Modifier.bringIntoViewRequester(labelBringIntoViewRequester)) {
                            IbisTextField(
                                value = labelText,
                                onValueChange = { labelText = it },
                                placeholder = { Text(stringResource(R.string.loc_c5ff4e34), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BitcoinOrange,
                                        unfocusedBorderColor = BorderColor,
                                        cursorColor = BitcoinOrange,
                                    ),
                                enabled = !silentMode && walletState.currentAddress != null,
                                trailingIcon = {
                                    val labelTargetAddress = displayAddress ?: walletState.currentAddress
                                    if (labelText.isNotEmpty() && labelTargetAddress != null) {
                                        TextButton(
                                            onClick = {
                                                onSaveLabel(labelTargetAddress, labelText)
                                                Toast.makeText(context, labelSavedToast, Toast.LENGTH_SHORT).show()
                                            },
                                            enabled = !silentMode,
                                        ) {
                                            Text(stringResource(R.string.loc_f55495e0), color = BitcoinOrange)
                                        }
                                    }
                                },
                            )
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.loc_2b196e9d),
                                    style =
                                        MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                        ),
                                    color = if (isSilentModeActive || isPayjoinBusy) TextSecondary.copy(alpha = 0.4f) else TextSecondary,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                SquareToggle(
                                    checked = embedLabelInQr && !isPayjoinBusy,
                                    onCheckedChange = { embedLabelInQr = it },
                                    enabled = !isSilentModeActive && !isPayjoinBusy && walletState.currentAddress != null,
                                    trackWidth = 36.dp,
                                    trackHeight = 20.dp,
                                    thumbSize = 14.dp,
                                    thumbPadding = 2.dp,
                                    trackCornerRadius = 3.dp,
                                    thumbCornerRadius = 2.dp,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IbisButton(
                onClick = onShowAllAddresses,
                modifier = Modifier.weight(1f),
                enabled = walletState.isInitialized,
            ) {
                Text(
                    text = stringResource(R.string.loc_5c96cb11),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            IbisButton(
                onClick = onShowAllUtxos,
                modifier = Modifier.weight(1f),
                enabled = walletState.isInitialized,
            ) {
                Text(
                    text = stringResource(R.string.loc_8bc041b3),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

private enum class L1ReceiveMode {
    STANDARD,
    SILENT,
    PAYJOIN,
}


