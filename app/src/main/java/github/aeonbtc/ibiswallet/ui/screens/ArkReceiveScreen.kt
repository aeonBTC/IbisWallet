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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import github.aeonbtc.ibiswallet.data.model.ArkReceiveKind
import github.aeonbtc.ibiswallet.data.model.ArkReceiveState
import github.aeonbtc.ibiswallet.nfc.NdefHostApduService
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.nfc.NfcShareUiState
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.NfcStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.ReceiveActionButton
import github.aeonbtc.ibiswallet.ui.components.ReceiveModeTab
import github.aeonbtc.ibiswallet.ui.components.SecureDialogSideEffect
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.theme.ArkRust
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TextTertiary
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.ArkAmountUtils
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.generateQrBitmap
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import github.aeonbtc.ibiswallet.util.normalizeSparkAddressLabelRef
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ArkReceiveScreen(
    receiveState: ArkReceiveState,
    arkAddressLabels: Map<String, String> = emptyMap(),
    denomination: String,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean,
    walletId: String? = null,
    /** True once Bark wallet handle is open (not merely paint-from-cache). */
    walletReady: Boolean = true,
    /** Initial tab (e.g. on-chain when opened from Boarding top-up). */
    initialKind: ArkReceiveKind = ArkReceiveKind.ARK_ADDRESS,
    /** Paint last known Ark/BTC address from prefs before Bark opens. */
    onPrimeCachedReceive: () -> Unit = {},
    /** Paint cached address for the active tab (avoids BTC waiting on mutex). */
    onPrimeCachedReceiveKind: (ArkReceiveKind) -> Unit = {},
    onReceive: (ArkReceiveKind, Long?, String, Boolean) -> Unit,
    onSaveAddressLabel: (String, String) -> Unit = { _, _ -> },
    onResetReceive: () -> Unit,
    onToggleDenomination: () -> Unit,
    /** False for BIP39-passphrase wallets - on-chain deposit can never board. */
    isOnchainDepositAvailable: Boolean = true,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val useSats = denomination == SecureStorage.DENOMINATION_SATS
    var receiveTab by remember(initialKind) {
        mutableIntStateOf(
            when (initialKind) {
                ArkReceiveKind.BOLT11_INVOICE -> 1
                ArkReceiveKind.BITCOIN_ADDRESS -> 2
                ArkReceiveKind.ARK_ADDRESS -> 0
            },
        )
    }
    var amountText by remember { mutableStateOf("") }
    var descriptionText by remember { mutableStateOf("") }
    var showAmountField by remember { mutableStateOf(false) }
    var showLabelField by remember { mutableStateOf(false) }
    var embedLabelInQr by remember { mutableStateOf(false) }
    var isUsdMode by remember { mutableStateOf(false) }
    var showEnlargedQr by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val amountBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showAmountField, "ark_receive_amount")
    val labelBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showLabelField, "ark_receive_label")

    androidx.compose.runtime.LaunchedEffect(isOnchainDepositAvailable) {
        if (!isOnchainDepositAvailable && receiveTab == 2) {
            receiveTab = 0
        }
    }
    val activeKind =
        when (receiveTab) {
            1 -> ArkReceiveKind.BOLT11_INVOICE
            2 -> if (isOnchainDepositAvailable) ArkReceiveKind.BITCOIN_ADDRESS else ArkReceiveKind.ARK_ADDRESS
            else -> ArkReceiveKind.ARK_ADDRESS
        }
    val amountSats =
        remember(amountText, useSats, isUsdMode, btcPrice) {
            ArkAmountUtils.parseAmountToSats(
                input = amountText,
                useSats = useSats,
                isUsdMode = isUsdMode,
                btcPrice = btcPrice,
            )
        }
    val requestedAmountSats = amountSats?.takeIf { showAmountField && it > 0 }
    val embeddedLabel = descriptionText.trim().takeIf { showLabelField && embedLabelInQr && it.isNotBlank() }
    val isLightningMode = activeKind == ArkReceiveKind.BOLT11_INVOICE
    val requestKind = activeKind
    val ready = receiveState as? ArkReceiveState.Ready
    val baseRequestText = ready?.takeIf { it.kind == requestKind }?.paymentRequest
    val requestText =
        when (activeKind) {
            ArkReceiveKind.BITCOIN_ADDRESS ->
                buildArkBitcoinRequest(
                    address = baseRequestText,
                    amountSats = requestedAmountSats,
                    label = embeddedLabel,
                )
            ArkReceiveKind.ARK_ADDRESS ->
                buildArkAddressRequest(
                    address = baseRequestText,
                    amountSats = requestedAmountSats,
                    label = embeddedLabel,
                )
            else -> baseRequestText
        }
    val currentQrBitmap = qrBitmap
    val displayText =
        when (activeKind) {
            ArkReceiveKind.BITCOIN_ADDRESS ->
                if (privacyMode && requestText != null) {
                    "****"
                } else {
                    formatArkReceiveText(baseRequestText)
                }
            else ->
                when {
                    privacyMode && requestText != null -> "****"
                    requestText != null -> formatArkReceiveText(requestText)
                    else -> stringResource(R.string.ark_receive_no_request)
                }
        }
    val screenTitle =
        when (activeKind) {
            ArkReceiveKind.ARK_ADDRESS -> stringResource(R.string.ark_receive_title)
            ArkReceiveKind.BOLT11_INVOICE -> stringResource(R.string.loc_869ffe29)
            ArkReceiveKind.BITCOIN_ADDRESS -> stringResource(R.string.loc_4126d5db)
        }
    val lightningRequestDescription = descriptionText.trim().takeIf { showLabelField && embedLabelInQr && it.isNotBlank() }.orEmpty()
    val lightningAmountSats = amountSats?.takeIf { isLightningMode && it > 0 }
    val paid = receiveState as? ArkReceiveState.Paid
    val isLightningPaid =
        isLightningMode &&
            paid != null &&
            paid.kind == ArkReceiveKind.BOLT11_INVOICE
    // A paid invoice is shown briefly for confirmation, then cleared like a
    // manual reset - a settled invoice can never be paid again, so leaving its
    // QR up only invites confusion. Guarded to the same payment request so a
    // manually started new invoice is never wiped.
    val paidRequest = paid?.takeIf { isLightningPaid }?.paymentRequest
    LaunchedEffect(paidRequest) {
        if (paidRequest.isNullOrBlank()) return@LaunchedEffect
        delay(LIGHTNING_PAID_AUTO_CLEAR_MS.milliseconds)
        if (receiveState.paymentRequest != paidRequest) {
            return@LaunchedEffect
        }
        amountText = ""
        descriptionText = ""
        showLabelField = false
        embedLabelInQr = false
        isUsdMode = false
        onResetReceive()
    }
    val isLightningReady = isLightningMode && requestText != null && !isLightningPaid
    val isLightningLoading = isLightningMode && receiveState is ArkReceiveState.Loading
    val lightningError = if (isLightningMode && receiveState is ArkReceiveState.Error) receiveState.message else null
    val canGenerateNewRequest =
        receiveState !is ArkReceiveState.Loading && walletReady
    val requestCopiedMessage = stringResource(R.string.ark_receive_request_copied)
    val labelSavedMessage = stringResource(R.string.ark_receive_label_saved)
    val copyArkRequest: () -> Unit = {
        requestText?.let {
            SecureClipboard.copyAndScheduleClear(context, it)
            Toast.makeText(context, requestCopiedMessage, Toast.LENGTH_SHORT).show()
        }
    }
    val shareRequestChooserTitle = stringResource(R.string.loc_ebbd9745)
    val labelTargetRequest =
        baseRequestText?.let(::normalizeSparkAddressLabelRef)
            ?: requestText?.let(::normalizeSparkAddressLabelRef)
    val savedOnchainAddressLabel =
        remember(baseRequestText, arkAddressLabels) {
            baseRequestText
                ?.let(::normalizeSparkAddressLabelRef)
                ?.let { arkAddressLabels[it] }
                .orEmpty()
        }
    // Drop the previous wallet's QR immediately on switch so a stale address is
    // never shown as the new wallet's. The prime/request effects below repaint it.
    LaunchedEffect(walletId) {
        qrBitmap = null
    }
    // Instant paint from prefs; confirm with Bark once ready.
    // Keyed on walletId so switching wallets while staying on this screen
    // reprimes for the new wallet instead of stranding the QR in Idle.
    LaunchedEffect(walletId) {
        onPrimeCachedReceive()
    }
    // Tab switch - paint that kind from cache immediately (don't wait on mutex/refresh).
    LaunchedEffect(walletId, requestKind) {
        when (requestKind) {
            ArkReceiveKind.BOLT11_INVOICE -> Unit
            ArkReceiveKind.BITCOIN_ADDRESS,
            ArkReceiveKind.ARK_ADDRESS,
            -> onPrimeCachedReceiveKind(requestKind)
        }
    }
    // receiveState is a key so a stale Ready from the previous wallet (read before
    // the switch reset lands) is followed by an Idle-triggered re-request for the
    // new wallet instead of stranding its QR. The Loading guard keeps the
    // Loading -> Ready transitions from firing duplicate receives.
    LaunchedEffect(walletId, requestKind, walletReady, receiveState) {
        when (requestKind) {
            ArkReceiveKind.BOLT11_INVOICE -> Unit
            ArkReceiveKind.BITCOIN_ADDRESS,
            ArkReceiveKind.ARK_ADDRESS,
            -> {
                if (receiveState is ArkReceiveState.Loading) return@LaunchedEffect
                val readyForKind =
                    (receiveState as? ArkReceiveState.Ready)?.takeIf { it.kind == requestKind }
                if (readyForKind != null) return@LaunchedEffect
                if (!walletReady) {
                    onPrimeCachedReceiveKind(requestKind)
                    return@LaunchedEffect
                }
                onReceive(requestKind, null, "", false)
            }
        }
    }

    LaunchedEffect(activeKind, baseRequestText, savedOnchainAddressLabel) {
        if (activeKind == ArkReceiveKind.BITCOIN_ADDRESS && savedOnchainAddressLabel.isNotBlank()) {
            descriptionText = savedOnchainAddressLabel
            showLabelField = true
        }
    }

    val savedArkAddressLabel =
        remember(baseRequestText, activeKind, arkAddressLabels) {
            if (activeKind != ArkReceiveKind.ARK_ADDRESS) {
                ""
            } else {
                baseRequestText
                    ?.let(::normalizeSparkAddressLabelRef)
                    ?.let { arkAddressLabels[it] }
                    .orEmpty()
            }
        }

    LaunchedEffect(activeKind, baseRequestText, savedArkAddressLabel) {
        if (activeKind == ArkReceiveKind.ARK_ADDRESS && savedArkAddressLabel.isNotBlank()) {
            descriptionText = savedArkAddressLabel
            showLabelField = true
        }
    }

    // Attach the typed label to the generated invoice so it survives navigation and is
    // visible in history / BIP 329 even when it was also embedded in the BOLT11 description.
    LaunchedEffect(requestText, isLightningReady, descriptionText, showLabelField, embedLabelInQr) {
        if (!isLightningReady || requestText.isNullOrBlank()) return@LaunchedEffect
        val typedLabel = descriptionText.trim().takeIf { showLabelField && it.isNotBlank() } ?: return@LaunchedEffect
        onSaveAddressLabel(normalizeSparkAddressLabelRef(requestText), typedLabel)
    }

    LaunchedEffect(requestText, privacyMode) {
        if (requestText == null || privacyMode) {
            qrBitmap = null
            return@LaunchedEffect
        }
        qrBitmap =
            withContext(Dispatchers.Default) {
                generateQrBitmap(requestText)
            }
    }

    val mainActivity = context as? MainActivity
    val nfcShareOwner = remember { Any() }
    val nfcAvailable = context.getNfcAvailability().canBroadcast
    val hasNfcSharePayload = nfcAvailable && requestText != null && !privacyMode && !isLightningPaid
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
    DisposableEffect(requestText, nfcAvailable, isLightningPaid, privacyMode) {
        if (hasNfcSharePayload) {
            NdefHostApduService.setNdefPayload(requestText)
        }
        onDispose {
            NdefHostApduService.setNdefPayload(null)
        }
    }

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
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCard),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = screenTitle,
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
                            ArkRust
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
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReceiveModeTab(
                        label = stringResource(R.string.ark_title),
                        selected = receiveTab == 0,
                        selectedColor = ArkRust,
                        modifier = Modifier.weight(1f),
                        onClick = { receiveTab = 0 },
                    )
                    ReceiveModeTab(
                        label = stringResource(R.string.ark_movement_lightning),
                        selected = receiveTab == 1,
                        selectedColor = LightningYellow,
                        modifier = Modifier.weight(1f),
                        onClick = { receiveTab = 1 },
                    )
                    if (isOnchainDepositAvailable) {
                        ReceiveModeTab(
                            label = stringResource(R.string.ark_receive_tab_onchain),
                            selected = receiveTab == 2,
                            selectedColor = BitcoinOrange,
                            modifier = Modifier.weight(1f),
                            onClick = { receiveTab = 2 },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isLightningMode && isLightningPaid) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.loc_739b859d),
                                style = MaterialTheme.typography.titleMedium,
                                color = SuccessGreen,
                                fontWeight = FontWeight.SemiBold,
                            )
                            paid.amountSats.takeIf { it > 0 }?.let { amount ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text =
                                        if (privacyMode) {
                                            "****"
                                        } else {
                                            "${formatArkAmountForReceive(amount, useSats)} ${arkDisplayUnit(useSats)}"
                                        },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                } else if (isLightningMode && !isLightningReady) {
                    when {
                        isLightningLoading -> {
                            Spacer(modifier = Modifier.height(16.dp))
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = LightningYellow,
                                strokeWidth = 3.dp,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(stringResource(R.string.loc_de610209), color = TextSecondary)
                        }

                        else -> {
                            lightningError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ErrorRed,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            ArkLightningInvoiceForm(
                                amountText = amountText,
                                amountInSats = amountSats,
                                useSats = useSats,
                                isUsdMode = isUsdMode,
                                btcPrice = btcPrice,
                                fiatCurrency = fiatCurrency,
                                privacyMode = privacyMode,
                                labelText = descriptionText,
                                showLabelField = showLabelField,
                                embedLabelInInvoice = embedLabelInQr,
                                invoiceText = requestText,
                                onSaveInvoiceLabel = onSaveAddressLabel,
                                onAmountTextChange = { amountText = it },
                                onUsdModeChange = {
                                    amountText =
                                        convertArkAmountForUsdToggle(
                                            currentText = amountText,
                                            currentAmountSats = amountSats,
                                            currentlyUsdMode = isUsdMode,
                                            useSats = useSats,
                                            btcPrice = btcPrice ?: 0.0,
                                        )
                                    isUsdMode = it
                                },
                                onShowLabelFieldChange = { showLabelField = it },
                                onLabelTextChange = { descriptionText = it },
                                onEmbedLabelInInvoiceChange = { embedLabelInQr = it },
                                onToggleDenomination = onToggleDenomination,
                            )
                        }
                    }
                } else if (isLightningMode && isLightningReady) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(IbisSpacing.RowRoomy),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(R.string.loc_5fd82ed8),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Box(
                                modifier = Modifier
                                    .size(252.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .combinedClickable(
                                        enabled = true,
                                        onClick = { showEnlargedQr = true },
                                        onLongClick = copyArkRequest,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (currentQrBitmap != null) {
                                    Image(
                                        bitmap = currentQrBitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.ark_receive_lightning_qr_cd),
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit,
                                    )
                                } else {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(32.dp),
                                        color = LightningYellow,
                                        strokeWidth = 3.dp,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatArkInvoicePreview(requestText),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier =
                                        Modifier
                                            .weight(1f, fill = false)
                                            .clickable(onClick = copyArkRequest),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.loc_a1329beb),
                                    tint = LightningYellow,
                                    modifier =
                                        Modifier
                                            .size(18.dp)
                                            .clickable(onClick = copyArkRequest),
                                )
                            }

                            lightningAmountSats?.let { amount ->
                                Spacer(modifier = Modifier.height(12.dp))
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = stringResource(R.string.loc_890d7574),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${formatArkAmountForReceive(amount, useSats)} ${arkDisplayUnit(useSats)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ArkRust,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    ready?.feeSats?.takeIf { it > 0L }?.let { fee ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.ark_ln_receive_fee_format,
                                                    formatArkAmountForReceive(fee, useSats) +
                                                        " ${arkDisplayUnit(useSats)}",
                                                ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }
                                    ready?.expiresAtSecs?.takeIf { it > 0L }?.let { expiresAt ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text =
                                                stringResource(
                                                    R.string.ark_receive_invoice_expires_format,
                                                    formatFullTimestamp(expiresAt * 1_000L, dateFormat),
                                                ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                        )
                                    }

                                    descriptionText.trim().takeIf { it.isNotBlank() }?.let { label ->
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = stringResource(R.string.loc_cf667fec),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary,
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (requestText != null) {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (qrBitmap != null) Color.White else DarkSurface)
                            .combinedClickable(
                                enabled = qrBitmap != null,
                                onClick = { showEnlargedQr = true },
                                onLongClick = copyArkRequest,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap!!.asImageBitmap(),
                                contentDescription = stringResource(R.string.ark_receive_qr_cd),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                        } else if (!privacyMode) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(28.dp),
                                color = ArkRust,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.ark_receive_hidden),
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkSurface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (receiveState is ArkReceiveState.Loading) {
                            CircularProgressIndicator(color = ArkRust)
                        } else {
                            Text(
                                text =
                                    when {
                                        privacyMode -> stringResource(R.string.ark_receive_hidden)
                                        activeKind == ArkReceiveKind.BOLT11_INVOICE ->
                                            stringResource(R.string.ark_receive_generate_request)
                                        else -> stringResource(R.string.ark_receive_generating)
                                    },
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (!isLightningMode) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = displayText,
                        style = IbisText.rowTitleLarge,
                        fontFamily = FontFamily.Monospace,
                        color = if (requestText != null) MaterialTheme.colorScheme.onBackground else TextSecondary,
                        maxLines = if (activeKind == ArkReceiveKind.BOLT11_INVOICE) 1 else 2,
                        overflow = if (activeKind == ArkReceiveKind.BOLT11_INVOICE) TextOverflow.Ellipsis else TextOverflow.Clip,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = requestText != null, onClick = copyArkRequest),
                        textAlign = TextAlign.Center,
                    )

                    receiveState.errorMessage()?.let {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(text = it, color = ErrorRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (!isLightningMode) {
                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReceiveActionButton(
                            text = stringResource(R.string.loc_ed8814bc),
                            icon = Icons.Default.ContentCopy,
                            tint = ArkRust,
                            enabled = requestText != null,
                            onClick = copyArkRequest,
                            iconSize = 17.dp,
                        )
                        ReceiveActionButton(
                            text = stringResource(R.string.loc_53ae02a5),
                            icon = Icons.Default.Refresh,
                            tint = ArkRust,
                            enabled = canGenerateNewRequest,
                            onClick = {
                                onReceive(requestKind, requestedAmountSats, embeddedLabel.orEmpty(), true)
                            },
                            iconSize = 20.dp,
                        )
                        ReceiveActionButton(
                            text = stringResource(R.string.loc_2ec7b25e),
                            icon = Icons.Default.Share,
                            tint = ArkRust,
                            enabled = requestText != null,
                            onClick = {
                                requestText?.let {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, it)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(
                                            intent,
                                            shareRequestChooserTitle,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
                if (!isLightningMode) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showAmountField = !showAmountField }
                                .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_890d7574),
                            style = IbisText.body16,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        SquareToggle(
                            checked = showAmountField,
                            onCheckedChange = { showAmountField = it },
                            checkedColor = ArkRust,
                        )
                    }

                    AnimatedVisibility(visible = showAmountField) {
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(amountBringIntoViewRequester),
                        ) {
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
                                if (btcPrice != null && btcPrice > 0) {
                                    Card(
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    amountText =
                                                        convertArkAmountForUsdToggle(
                                                            currentText = amountText,
                                                            currentAmountSats = amountSats,
                                                            currentlyUsdMode = isUsdMode,
                                                            useSats = useSats,
                                                            btcPrice = btcPrice,
                                                        )
                                                    isUsdMode = !isUsdMode
                                                },
                                        shape = RoundedCornerShape(8.dp),
                                        colors =
                                            CardDefaults.cardColors(
                                                containerColor =
                                                    if (isUsdMode) {
                                                        ArkRust.copy(alpha = 0.15f)
                                                    } else {
                                                        DarkSurface
                                                    },
                                            ),
                                        border = BorderStroke(1.dp, if (isUsdMode) ArkRust else BorderColor),
                                    ) {
                                        Text(
                                            text = fiatCurrency,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isUsdMode) ArkRust else TextSecondary,
                                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                                        )
                                    }
                                }
                            }

                            val conversionText =
                                if (
                                    amountText.isNotEmpty() &&
                                    amountSats != null &&
                                    amountSats > 0 &&
                                    btcPrice != null &&
                                    btcPrice > 0
                                ) {
                                    if (privacyMode) {
                                        "â‰ˆ ****"
                                    } else if (isUsdMode) {
                                        "â‰ˆ ${formatArkAmountForReceive(amountSats, useSats)} ${arkDisplayUnit(useSats)}"
                                    } else {
                                        val usdValue = (amountSats / 100_000_000.0) * btcPrice
                                        "â‰ˆ ${formatArkFiat(usdValue, fiatCurrency)}"
                                    }
                                } else {
                                    null
                                }

                            IbisTextField(
                                value = amountText,
                                onValueChange = { input ->
                                    when {
                                        isUsdMode -> {
                                            if (input.isEmpty() || input.matches(AmountInputPatterns.TWO_DECIMAL_REGEX)) {
                                                amountText = input
                                            }
                                        }
                                        useSats -> {
                                            amountText = input.filter { c -> c.isDigit() }
                                        }
                                        else -> {
                                            if (input.isEmpty() || input.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX)) {
                                                amountText = input
                                            }
                                        }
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
                                suffix =
                                    if (conversionText != null) {
                                        {
                                            Text(
                                                text = conversionText,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = ArkRust,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = if (useSats && !isUsdMode) KeyboardType.Number else KeyboardType.Decimal,
                                ),
                                shape = RoundedCornerShape(8.dp),
                                colors = arkTextFieldColors(),
                            )
                        }
                    }

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showLabelField = !showLabelField }
                                .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_cf667fec),
                            style = IbisText.body16,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        SquareToggle(
                            checked = showLabelField,
                            onCheckedChange = { showLabelField = it },
                            checkedColor = ArkRust,
                        )
                    }

                    AnimatedVisibility(visible = showLabelField) {
                        Column(modifier = Modifier.bringIntoViewRequester(labelBringIntoViewRequester)) {
                            IbisTextField(
                                value = descriptionText,
                                onValueChange = { descriptionText = it },
                                placeholder = { Text(stringResource(R.string.loc_9873e592), color = TextSecondary.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = arkTextFieldColors(),
                                trailingIcon = {
                                    if (descriptionText.isNotBlank() && labelTargetRequest != null) {
                                        TextButton(
                                            onClick = {
                                                onSaveAddressLabel(labelTargetRequest, descriptionText)
                                                Toast.makeText(context, labelSavedMessage, Toast.LENGTH_SHORT).show()
                                            },
                                        ) {
                                            Text(stringResource(R.string.loc_f55495e0), color = ArkRust)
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
                                    color = TextSecondary,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                SquareToggle(
                                    checked = embedLabelInQr,
                                    onCheckedChange = { embedLabelInQr = it },
                                    checkedColor = ArkRust,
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
        }

        if (isLightningMode && (isLightningReady || isLightningPaid)) {
            Spacer(modifier = Modifier.height(8.dp))
            IbisPrimaryButton(
                onClick = {
                    amountText = ""
                    descriptionText = ""
                    showLabelField = false
                    embedLabelInQr = false
                    isUsdMode = false
                    onResetReceive()
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                accentColor = LightningYellow,
            ) {
                Text(
                    text = stringResource(R.string.loc_777771dd),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        if (isLightningMode && !isLightningReady && !isLightningLoading && !isLightningPaid) {
            Spacer(modifier = Modifier.height(8.dp))
            IbisPrimaryButton(
                onClick = {
                    focusManager.clearFocus(force = true)
                    amountSats?.let { amount ->
                        onReceive(
                            ArkReceiveKind.BOLT11_INVOICE,
                            amount,
                            lightningRequestDescription,
                            true,
                        )
                    }
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                enabled = amountSats?.let { it > 0 } == true,
                accentColor = LightningYellow,
            ) {
                Text(
                    text = stringResource(R.string.loc_91a0293c),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
internal fun arkTextFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ArkRust,
        unfocusedBorderColor = BorderColor,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        cursorColor = ArkRust,
    )

@Composable
private fun ArkLightningInvoiceForm(
    amountText: String,
    amountInSats: Long?,
    useSats: Boolean,
    isUsdMode: Boolean,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
    labelText: String,
    showLabelField: Boolean,
    embedLabelInInvoice: Boolean,
    invoiceText: String? = null,
    onSaveInvoiceLabel: (String, String) -> Unit = { _, _ -> },
    onAmountTextChange: (String) -> Unit,
    onUsdModeChange: (Boolean) -> Unit,
    onShowLabelFieldChange: (Boolean) -> Unit,
    onLabelTextChange: (String) -> Unit,
    onEmbedLabelInInvoiceChange: (Boolean) -> Unit,
    onToggleDenomination: () -> Unit,
) {
    val context = LocalContext.current
    val labelSavedMessage = stringResource(R.string.ark_receive_label_saved)
    val labelBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showLabelField, "ark_lightning_invoice_label")

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(IbisSpacing.RowRoomy),
        ) {
            Text(
                text = stringResource(R.string.loc_c5f4423b),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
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
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onUsdModeChange(!isUsdMode) },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isUsdMode) ArkRust.copy(alpha = 0.15f) else DarkCard,
                        ),
                        border = BorderStroke(1.dp, if (isUsdMode) ArkRust else BorderColor),
                    ) {
                        Text(
                            text = fiatCurrency,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUsdMode) ArkRust else TextSecondary,
                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                        )
                    }
                }
            }

            val conversionText =
                if (amountText.isNotEmpty() && amountInSats != null && amountInSats > 0 && btcPrice != null && btcPrice > 0) {
                    if (privacyMode) {
                        "â‰ˆ ****"
                    } else if (isUsdMode) {
                        "â‰ˆ ${formatArkAmountForReceive(amountInSats, useSats)} ${arkDisplayUnit(useSats)}"
                    } else {
                        val usdValue = (amountInSats / 100_000_000.0) * btcPrice
                        "â‰ˆ ${formatArkFiat(usdValue, fiatCurrency)}"
                    }
                } else {
                    null
                }

            IbisTextField(
                value = amountText,
                onValueChange = { input ->
                    when {
                        isUsdMode -> {
                            if (input.isEmpty() || input.matches(AmountInputPatterns.TWO_DECIMAL_REGEX)) {
                                onAmountTextChange(input)
                            }
                        }

                        useSats -> onAmountTextChange(input.filter { c -> c.isDigit() })
                        else -> {
                            if (input.isEmpty() || input.matches(AmountInputPatterns.EIGHT_DECIMAL_REGEX)) {
                                onAmountTextChange(input)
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
                        color = TextTertiary,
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
                suffix =
                    if (conversionText != null) {
                        {
                            Text(
                                text = conversionText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = ArkRust,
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
                    focusedBorderColor = ArkRust,
                    unfocusedBorderColor = BorderColor,
                    cursorColor = ArkRust,
                ),
            )

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onShowLabelFieldChange(!showLabelField) }
                        .padding(top = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.loc_cf667fec),
                    style = IbisText.body16,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                SquareToggle(
                    checked = showLabelField,
                    onCheckedChange = { onShowLabelFieldChange(it) },
                    checkedColor = LightningYellow,
                )
            }

            AnimatedVisibility(visible = showLabelField) {
                Column(modifier = Modifier.bringIntoViewRequester(labelBringIntoViewRequester)) {
                    IbisTextField(
                        value = labelText,
                        onValueChange = onLabelTextChange,
                        placeholder = { Text(stringResource(R.string.loc_1c8c54ce), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LightningYellow,
                            unfocusedBorderColor = BorderColor,
                            cursorColor = LightningYellow,
                        ),
                        trailingIcon = {
                            if (labelText.isNotBlank() && invoiceText != null) {
                                TextButton(
                                    onClick = {
                                        onSaveInvoiceLabel(
                                            normalizeSparkAddressLabelRef(invoiceText),
                                            labelText.trim(),
                                        )
                                        Toast.makeText(context, labelSavedMessage, Toast.LENGTH_SHORT).show()
                                    },
                                ) {
                                    Text(stringResource(R.string.loc_f55495e0), color = LightningYellow)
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
                            text = stringResource(R.string.loc_982772df),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        SquareToggle(
                            checked = embedLabelInInvoice,
                            onCheckedChange = onEmbedLabelInInvoiceChange,
                            checkedColor = LightningYellow,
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

private fun convertArkAmountForUsdToggle(
    currentText: String,
    currentAmountSats: Long?,
    currentlyUsdMode: Boolean,
    useSats: Boolean,
    btcPrice: Double,
): String {
    if (currentText.isBlank()) return ""
    val sats = currentAmountSats ?: return ""
    return if (!currentlyUsdMode) {
        val usdValue = (sats / 100_000_000.0) * btcPrice
        String.format(Locale.US, "%.2f", usdValue)
    } else if (useSats) {
        sats.toString()
    } else {
        String.format(Locale.US, "%.8f", sats / 100_000_000.0)
    }
}

private fun formatArkAmountForReceive(
    sats: Long,
    useSats: Boolean,
): String {
    return if (useSats) {
        NumberFormat.getNumberInstance(Locale.US).format(sats)
    } else {
        String.format(Locale.US, "%.8f", sats / 100_000_000.0)
    }
}

@Composable
private fun arkDisplayUnit(useSats: Boolean): String =
    if (useSats) {
        stringResource(R.string.loc_9384ed0d)
    } else {
        "BTC"
    }

private fun formatArkFiat(
    amount: Double,
    fiatCurrency: String,
): String = "${fiatCurrency.uppercase(Locale.US)} ${String.format(Locale.US, "%.2f", amount)}"

private fun formatArkReceiveText(requestText: String?): String {
    if (requestText == null) return ""
    val edgeCharacters = 10
    val minimumLengthToShorten = edgeCharacters * 2
    if (requestText.length <= minimumLengthToShorten) return requestText
    return "${requestText.take(edgeCharacters)}...${requestText.takeLast(edgeCharacters)}"
}

private fun formatArkInvoicePreview(invoice: String?): String {
    if (invoice == null) return ""
    val edgeCharacters = 8
    val minimumLengthToShorten = edgeCharacters * 2
    if (invoice.length <= minimumLengthToShorten) return invoice
    return "${invoice.take(edgeCharacters)}...${invoice.takeLast(edgeCharacters)}"
}

private fun buildArkBitcoinRequest(
    address: String?,
    amountSats: Long?,
    label: String?,
): String? {
    val baseAddress = address ?: return null
    if (amountSats == null && label == null) return baseAddress

    val params = mutableListOf<String>()
    amountSats?.let {
        val btcAmount = it.toDouble() / 100_000_000.0
        params += "amount=${String.format(Locale.US, "%.8f", btcAmount)}"
    }
    label?.let {
        params += "label=${URLEncoder.encode(it, "UTF-8")}"
    }
    return "bitcoin:$baseAddress?${params.joinToString("&")}"
}

private fun buildArkAddressRequest(
    address: String?,
    amountSats: Long?,
    label: String?,
): String? {
    val baseAddress = address ?: return null
    if (amountSats == null && label == null) return baseAddress
    val params = mutableListOf<String>()
    amountSats?.let {
        val btcAmount = it.toDouble() / 100_000_000.0
        params += "amount=${String.format(Locale.US, "%.8f", btcAmount)}"
    }
    label?.let {
        params += "label=${URLEncoder.encode(it, "UTF-8")}"
    }
    return "$baseAddress?${params.joinToString("&")}"
}

/** Confirmation beat before a paid Lightning invoice auto-clears. */
private const val LIGHTNING_PAID_AUTO_CLEAR_MS = 2_500L

private fun ArkReceiveState.errorMessage(): String? =
    (this as? ArkReceiveState.Error)?.message

