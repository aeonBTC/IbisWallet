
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import github.aeonbtc.ibiswallet.data.model.LiquidAsset
import github.aeonbtc.ibiswallet.nfc.NdefHostApduService
import github.aeonbtc.ibiswallet.nfc.NfcRuntimeStatus
import github.aeonbtc.ibiswallet.nfc.NfcShareUiState
import github.aeonbtc.ibiswallet.ui.components.AmountLabel
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.NfcStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.ReceiveActionButton
import github.aeonbtc.ibiswallet.ui.components.SecureDialogSideEffect
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.LiquidTeal
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.AmountInputPatterns
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.generateQrBitmap
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun LiquidReceiveScreen(
    liquidAddress: String? = null,
    walletId: String? = null,
    currentAddressLabel: String? = null,
    denomination: String = SecureStorage.DENOMINATION_BTC,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    privacyMode: Boolean = false,
    selectedAssetId: String? = null,
    onEnsureLiquidAddress: () -> Unit = {},
    onGenerateLiquidAddress: () -> Unit = {},
    onSaveLiquidAddressLabel: (String, String) -> Unit = { _, _ -> },
    onShowAllAddresses: () -> Unit = {},
    onShowAllUtxos: () -> Unit = {},
    onToggleDenomination: () -> Unit = {},
) {
    val context = LocalContext.current
    val receiveShareRequestTitle = stringResource(R.string.receive_share_request_title)
    val receiveNoShareAppMessage = stringResource(R.string.receive_no_share_app)
    val addressCopiedMessage = stringResource(R.string.loc_b6b10bfe)
    val labelSavedMessage = stringResource(R.string.loc_171555e8)
    val useSats = denomination == SecureStorage.DENOMINATION_SATS

    var amountText by remember { mutableStateOf("") }
    var isUsdMode by remember { mutableStateOf(false) }
    var showAmountField by remember { mutableStateOf(false) }
    var showEnlargedQr by remember { mutableStateOf(false) }
    var showLabelField by remember { mutableStateOf(false) }
    var labelText by remember { mutableStateOf("") }
    var embedLabelInQr by remember(liquidAddress) { mutableStateOf(false) }
    var liquidQrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val amountBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showAmountField, "liquid_receive_amount")
    val labelBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showLabelField, "liquid_receive_label")

    val amountInSats =
        remember(amountText, useSats, isUsdMode, btcPrice) {
            if (amountText.isEmpty()) {
                null
            } else if (isUsdMode && btcPrice != null && btcPrice > 0) {
                amountText.toDoubleOrNull()?.let { usd ->
                    ((usd / btcPrice) * 100_000_000).roundToLong()
                }
            } else if (useSats) {
                amountText.toLongOrNull()
            } else {
                amountText.toDoubleOrNull()?.let { lbtc ->
                    (lbtc * 100_000_000).roundToLong()
                }
            }
        }

    val isNonLbtcAsset = selectedAssetId != null &&
        selectedAssetId != LiquidAsset.LBTC_ASSET_ID

    val liquidRequestContent =
        remember(liquidAddress, amountInSats, showAmountField, labelText, showLabelField, embedLabelInQr, selectedAssetId) {
            liquidAddress?.let { address ->
                val liquidAmountSats = amountInSats?.takeIf { showAmountField && it > 0 }
                val label = labelText.trim().takeIf { showLabelField && embedLabelInQr && it.isNotBlank() }
                if (liquidAmountSats != null || label != null || isNonLbtcAsset) {
                    val params = mutableListOf<String>()
                    liquidAmountSats?.let {
                        val liquidAmount = it.toDouble() / 100_000_000.0
                        params += "amount=${String.format(Locale.US, "%.8f", liquidAmount)}"
                    }
                    label?.let {
                        params += "label=${URLEncoder.encode(it, "UTF-8")}"
                    }
                    // Always include assetid once the URI has any params - wallets like
                    // Aqua reject payment requests without an explicit assetid
                    // (id_invalid_payment_request_assetid), defaulting to L-BTC is not
                    // universal.
                    params += "assetid=${selectedAssetId ?: LiquidAsset.LBTC_ASSET_ID}"
                    "liquidnetwork:$address?${params.joinToString("&")}"
                } else {
                    address
                }
            }
        }
    val activeQrContent = liquidRequestContent
    val copyLiquidRequest: () -> Unit = {
        liquidRequestContent?.let { content ->
            SecureClipboard.copyAndScheduleClear(context, content)
            Toast.makeText(context, addressCopiedMessage, Toast.LENGTH_SHORT).show()
        }
    }

    // Drop the previous wallet's QR immediately on switch so a stale address is
    // never shown as the new wallet's.
    LaunchedEffect(walletId) {
        liquidQrBitmap = null
    }

    LaunchedEffect(activeQrContent) {
        liquidQrBitmap =
            activeQrContent?.let { content ->
                withContext(Dispatchers.Default) {
                    generateQrBitmap(content)
                }
            }
    }

    LaunchedEffect(liquidAddress) {
        if (liquidAddress == null) {
            onEnsureLiquidAddress()
        }
    }

    LaunchedEffect(liquidAddress, currentAddressLabel) {
        val savedAddressLabel = currentAddressLabel.orEmpty()
        labelText = savedAddressLabel
        if (savedAddressLabel.isNotBlank()) {
            showLabelField = true
        }
    }

    val mainActivity = context as? MainActivity
    val nfcShareOwner = remember { Any() }
    val nfcAvailable = context.getNfcAvailability().canBroadcast
    val hasNfcSharePayload = nfcAvailable && activeQrContent != null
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
    DisposableEffect(activeQrContent, nfcAvailable) {
        if (nfcAvailable && activeQrContent != null) {
            NdefHostApduService.setNdefPayload(activeQrContent)
        }
        onDispose {
            NdefHostApduService.setNdefPayload(null)
        }
    }

    if (showEnlargedQr && liquidQrBitmap != null) {
        Dialog(
            onDismissRequest = { showEnlargedQr = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            SecureDialogSideEffect()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .clickable { showEnlargedQr = false },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(320.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(16.dp),
                    ) {
                        Image(
                            bitmap = liquidQrBitmap!!.asImageBitmap(),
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
                    text = stringResource(R.string.liquid_receive_title),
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
                            LiquidTeal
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

                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White)
                        .combinedClickable(
                            enabled = liquidAddress != null,
                            onClick = { showEnlargedQr = true },
                            onLongClick = copyLiquidRequest,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (liquidQrBitmap != null && liquidAddress != null) {
                        Image(
                            bitmap = liquidQrBitmap!!.asImageBitmap(),
                            contentDescription = stringResource(R.string.common_liquid_qr),
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Text(
                            text = if (liquidAddress != null) stringResource(R.string.loc_da2e3020) else stringResource(R.string.loc_fb85740c),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text =
                        formatLiquidReceiveAddress(
                            liquidAddress,
                            stringResource(R.string.loc_fb85740c),
                        ),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 18.sp,
                        lineHeight = 25.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = if (liquidAddress != null) MaterialTheme.colorScheme.onBackground else TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = liquidRequestContent != null, onClick = copyLiquidRequest)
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
                        tint = LiquidTeal,
                        onClick = copyLiquidRequest,
                        enabled = liquidAddress != null,
                        iconSize = 17.dp,
                    )
                    ReceiveActionButton(
                        text = stringResource(R.string.loc_53ae02a5),
                        icon = Icons.Default.Refresh,
                        tint = LiquidTeal,
                        onClick = onGenerateLiquidAddress,
                        enabled = liquidAddress != null,
                        iconSize = 20.dp,
                    )
                    ReceiveActionButton(
                        text = stringResource(R.string.loc_2ec7b25e),
                        icon = Icons.Default.Share,
                        tint = LiquidTeal,
                        onClick = {
                            liquidRequestContent?.let { content ->
                                val shareIntent =
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, content)
                                    }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, receiveShareRequestTitle),
                                    )
                                }.onFailure {
                                    Toast.makeText(context, receiveNoShareAppMessage, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        enabled = liquidRequestContent != null,
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Amount toggle
                    Row(
                        modifier = Modifier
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
                            checkedColor = LiquidTeal,
                        )
                    }

                    AnimatedVisibility(visible = showAmountField) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(amountBringIntoViewRequester),
                        ) {
                            Row(
                                modifier = Modifier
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
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                isUsdMode = !isUsdMode
                                                amountText = ""
                                            },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor =
                                                if (isUsdMode) {
                                                    LiquidTeal.copy(alpha = 0.15f)
                                                } else {
                                                    DarkSurface
                                                },
                                        ),
                                        border = BorderStroke(1.dp, if (isUsdMode) LiquidTeal else BorderColor),
                                    ) {
                                        Text(
                                            text = fiatCurrency,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isUsdMode) LiquidTeal else TextSecondary,
                                            modifier = Modifier.padding(IbisSpacing.RowCompact),
                                        )
                                    }
                                }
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
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions =
                                    KeyboardOptions(
                                        keyboardType = if (useSats && !isUsdMode) KeyboardType.Number else KeyboardType.Decimal,
                                    ),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LiquidTeal,
                                    unfocusedBorderColor = BorderColor,
                                    cursorColor = LiquidTeal,
                                ),
                                enabled = liquidAddress != null,
                            )

                            if (amountText.isNotEmpty() && amountInSats != null && amountInSats > 0 && btcPrice != null && btcPrice > 0) {
                                val conversionText =
                                    if (privacyMode) {
                                        "≈ ****"
                                    } else if (isUsdMode) {
                                        "≈ ${formatLiquidAmountForReceive(amountInSats.toULong(), useSats)} ${liquidDisplayUnit(useSats)}"
                                    } else {
                                        val usdValue = (amountInSats / 100_000_000.0) * btcPrice
                                        "≈ ${String.format(Locale.US, "%.2f", usdValue)} $fiatCurrency"
                                    }
                                Text(
                                    text = conversionText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LiquidTeal,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
                                )
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }

                    // Label toggle
                    Row(
                        modifier = Modifier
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
                            checkedColor = LiquidTeal,
                        )
                    }

                    AnimatedVisibility(visible = showLabelField) {
                        Column(modifier = Modifier.bringIntoViewRequester(labelBringIntoViewRequester)) {
                            IbisTextField(
                                value = labelText,
                                onValueChange = { labelText = it },
                                placeholder = { Text(stringResource(R.string.loc_c5ff4e34), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = LiquidTeal,
                                    unfocusedBorderColor = BorderColor,
                                    cursorColor = LiquidTeal,
                                ),
                                enabled = liquidAddress != null,
                                trailingIcon = {
                                    if (labelText.isNotEmpty() && liquidAddress != null) {
                                        TextButton(
                                            onClick = {
                                                onSaveLiquidAddressLabel(liquidAddress, labelText)
                                                Toast.makeText(context, labelSavedMessage, Toast.LENGTH_SHORT).show()
                                            },
                                        ) {
                                            Text(stringResource(R.string.loc_f55495e0), color = LiquidTeal)
                                        }
                                    }
                                },
                            )
                            Row(
                                modifier = Modifier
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
                                    enabled = liquidAddress != null,
                                    checkedColor = LiquidTeal,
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
                enabled = liquidAddress != null,
            ) {
                Text(
                    text = stringResource(R.string.loc_5c96cb11),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            IbisButton(
                onClick = onShowAllUtxos,
                modifier = Modifier.weight(1f),
                enabled = liquidAddress != null,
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

private fun formatLiquidAmountForReceive(
    sats: ULong,
    useSats: Boolean,
): String {
    return if (useSats) {
        java.text.NumberFormat.getNumberInstance(Locale.US).format(sats.toLong())
    } else {
        val lbtc = sats.toDouble() / 100_000_000.0
        String.format(Locale.US, "%.8f", lbtc)
    }
}

private fun liquidDisplayUnit(useSats: Boolean): String = if (useSats) "sats" else "BTC"

private fun formatLiquidReceiveAddress(address: String?, fallback: String): String {
    if (address == null) return fallback
    val edgeCharacters = 10
    val minimumLengthToShorten = edgeCharacters * 2
    if (address.length <= minimumLengthToShorten) return address
    return "${address.take(edgeCharacters)}...${address.takeLast(edgeCharacters)}"
}
