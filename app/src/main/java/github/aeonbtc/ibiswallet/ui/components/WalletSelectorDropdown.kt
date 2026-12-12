package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.LightningNodeConfig
import github.aeonbtc.ibiswallet.data.model.LightningNodeListCopy
import github.aeonbtc.ibiswallet.data.model.SeedFormat
import github.aeonbtc.ibiswallet.data.model.StoredWallet
import github.aeonbtc.ibiswallet.data.model.WalletKind
import github.aeonbtc.ibiswallet.ui.screens.formatBalanceDate
import github.aeonbtc.ibiswallet.ui.theme.ArkRust
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisMotion
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.LiquidTeal
import github.aeonbtc.ibiswallet.ui.theme.SparkPurple
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TextTertiary

@Composable
private fun rememberLightningNodeListCopy(): LightningNodeListCopy {
    val serverFormat = stringResource(R.string.ln_node_list_server_format)
    val serverNotConfigured = stringResource(R.string.ln_node_list_server_not_configured)
    val portFormat = stringResource(R.string.ln_node_list_port_format)
    val relayFormat = stringResource(R.string.ln_node_list_relay_format)
    val configured = stringResource(R.string.ln_node_list_configured)
    val notConfigured = stringResource(R.string.ln_node_list_not_configured)
    val modeHttp = stringResource(R.string.ln_node_list_mode_http)
    val modeSsl = stringResource(R.string.ln_node_list_mode_ssl)
    val modeSslPin = stringResource(R.string.ln_node_list_mode_ssl_pin)
    val pubkeyFormat = stringResource(R.string.ln_node_list_pubkey_format)
    val addressFormat = stringResource(R.string.ln_node_list_address_format)
    return remember(
        serverFormat,
        serverNotConfigured,
        portFormat,
        relayFormat,
        configured,
        notConfigured,
        modeHttp,
        modeSsl,
        modeSslPin,
        pubkeyFormat,
        addressFormat,
    ) {
        LightningNodeListCopy(
            serverFormat = serverFormat,
            serverNotConfigured = serverNotConfigured,
            portFormat = portFormat,
            relayFormat = relayFormat,
            configured = configured,
            notConfigured = notConfigured,
            modeHttp = modeHttp,
            modeSsl = modeSsl,
            modeSslPin = modeSslPin,
            pubkeyFormat = pubkeyFormat,
            addressFormat = addressFormat,
        )
    }
}

/**
 * Wallet name + chevron that sits inside the TopAppBar title slot.
 * The actual panel is rendered separately via [WalletSelectorPanel].
 */
@Composable
fun WalletSelectorDropdown(
    activeWallet: StoredWallet?,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = IbisMotion.quickSpec(),
        label = "chevron",
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier.clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onToggle,
            ),
    ) {
        Text(
            text = activeWallet?.name ?: "Ibis Wallet",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = stringResource(R.string.multisig_wizard_select_wallet),
            tint = TextSecondary,
            modifier =
                Modifier
                    .size(26.dp)
                    .rotate(chevronRotation),
        )
    }
}

/**
 * Full-width panel that slides down below the top bar.
 * Uses the same [DarkBackground] so it feels like the header expanding.
 * Place this in a Box that overlays the screen content.
 */
@Composable
fun WalletSelectorPanel(
    activeWallet: StoredWallet?,
    wallets: List<StoredWallet>,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelectWallet: (String) -> Unit,
    onManageWallets: () -> Unit = {},
    onFullSync: (StoredWallet) -> Unit = {},
    syncingWalletId: String? = null,
    lastFullSyncTimes: Map<String, Long?> = emptyMap(),
    layer2Enabled: Boolean = false,
    liquidLayer2Enabled: Boolean = layer2Enabled,
    sparkLayer2Enabled: Boolean = layer2Enabled,
    arkLayer2Enabled: Boolean = false,
    lightningNodeLayer2Enabled: Boolean = false,
    isLiquidEnabledForWallet: (String) -> Boolean = { false },
    isSparkEnabledForWallet: (String) -> Boolean = { false },
    isArkEnabledForWallet: (String) -> Boolean = { false },
    isLightningEnabledForWallet: (String) -> Boolean = { false },
    isLiquidWatchOnlyForWallet: (String) -> Boolean = { false },
    onSetLiquidEnabledForWallet: (String, Boolean) -> Unit = { _, _ -> },
    onSetSparkEnabledForWallet: (String, Boolean) -> Unit = { _, _ -> },
    onSetArkEnabledForWallet: (String, Boolean) -> Unit = { _, _ -> },
    onSetLightningEnabledForWallet: (String, Boolean) -> Unit = { _, _ -> },
    isWalletLockAvailable: Boolean = false,
    onSetWalletLocked: (String, Boolean) -> Unit = { _, _ -> },
    lightningConfigForWallet: (String) -> LightningNodeConfig? = { null },
    /** Bump when a node connection config is saved so Server/Port/Mode lines refresh. */
    lightningConfigRevision: Int = 0,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
) {
    val dismissThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    var accumulatedSwipeUpPx by remember(expanded) { mutableFloatStateOf(0f) }
    val lightningNodeTitle = stringResource(R.string.ln_node_title)
    val lightningListCopy = rememberLightningNodeListCopy()

    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(animationSpec = IbisMotion.quick),
        exit = fadeOut(animationSpec = IbisMotion.quick),
        modifier =
            Modifier
                .fillMaxSize()
                .zIndex(10f),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .pointerInput(expanded, dismissThresholdPx) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { _, dragAmount ->
                                    accumulatedSwipeUpPx =
                                        if (dragAmount < 0f) {
                                            accumulatedSwipeUpPx + -dragAmount
                                        } else {
                                            0f
                                        }
                                },
                                onDragEnd = {
                                    if (accumulatedSwipeUpPx >= dismissThresholdPx) {
                                        onDismiss()
                                    }
                                    accumulatedSwipeUpPx = 0f
                                },
                                onDragCancel = {
                                    accumulatedSwipeUpPx = 0f
                                },
                            )
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = onDismiss,
                        ),
            )

            AnimatedVisibility(
                visible = expanded,
                enter =
                    slideInVertically(
                        initialOffsetY = { -it / 3 },
                        animationSpec = IbisMotion.standardSpec(),
                    ) +
                        expandVertically(
                            expandFrom = Alignment.Top,
                            animationSpec = IbisMotion.standardSpec(),
                        ) +
                        fadeIn(animationSpec = IbisMotion.quick),
                exit =
                    slideOutVertically(
                        targetOffsetY = { -it / 4 },
                        animationSpec = IbisMotion.quickSpec(),
                    ) +
                        shrinkVertically(
                            shrinkTowards = Alignment.Top,
                            animationSpec = IbisMotion.quickSpec(),
                        ) +
                        fadeOut(animationSpec = IbisMotion.quick),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(DarkBackground)
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClick = {}, // consume clicks so they don't hit scrim
                            ),
                ) {
                    LazyColumn(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 500.dp),
                    ) {
                        items(wallets, key = { it.id }) { wallet ->
                            val isActive = wallet.id == activeWallet?.id
                            // read revision so host/port/mode update without reconnect
                            @Suppress("UNUSED_EXPRESSION")
                            lightningConfigRevision
                            val lnConfig =
                                if (wallet.walletKind == WalletKind.LIGHTNING_NODE) {
                                    lightningConfigForWallet(wallet.id)
                                } else {
                                    null
                                }
                            WalletPanelItem(
                                wallet = wallet,
                                isActive = isActive,
                                isSyncing = syncingWalletId == wallet.id,
                                lastFullSyncTime = lastFullSyncTimes[wallet.id],
                                dateFormat = dateFormat,
                                layer2Enabled = layer2Enabled,
                                liquidLayer2Enabled = liquidLayer2Enabled,
                                sparkLayer2Enabled = sparkLayer2Enabled,
                                arkLayer2Enabled = arkLayer2Enabled,
                                lightningNodeLayer2Enabled = lightningNodeLayer2Enabled,
                                isLiquidEnabled = isLiquidEnabledForWallet(wallet.id),
                                isSparkEnabled = isSparkEnabledForWallet(wallet.id),
                                isArkEnabled = isArkEnabledForWallet(wallet.id),
                                isLightningEnabled = isLightningEnabledForWallet(wallet.id),
                                isLiquidWatchOnly = isLiquidWatchOnlyForWallet(wallet.id),
                                isWalletLockAvailable = isWalletLockAvailable,
                                lightningTypeLabel = lnConfig?.listTypeLabel(lightningNodeTitle),
                                lightningDetail = lnConfig?.listDetailLine(lightningListCopy),
                                lightningPort = lnConfig?.listPortLine(lightningListCopy),
                                lightningMeta = lnConfig?.listMetaLine(lightningListCopy),
                                onClick = {
                                    if (!isActive) {
                                        onSelectWallet(wallet.id)
                                    }
                                    onDismiss()
                                },
                                onSync = { onFullSync(wallet) },
                                onSetLiquidEnabled = { enabled ->
                                    onSetLiquidEnabledForWallet(wallet.id, enabled)
                                },
                                onSetSparkEnabled = { enabled ->
                                    onSetSparkEnabledForWallet(wallet.id, enabled)
                                },
                                onSetArkEnabled = { enabled ->
                                    onSetArkEnabledForWallet(wallet.id, enabled)
                                },
                                onSetLightningEnabled = { enabled ->
                                    onSetLightningEnabledForWallet(wallet.id, enabled)
                                },
                                onSetWalletLocked = { locked ->
                                    onSetWalletLocked(wallet.id, locked)
                                },
                            )
                            HorizontalDivider(
                                color = BorderColor,
                                thickness = 1.dp,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onManageWallets()
                                }
                                .padding(IbisSpacing.RowRoomy),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = BitcoinOrange,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.loc_bcb6fe62),
                            style = MaterialTheme.typography.bodyLarge,
                            color = BitcoinOrange,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.4f),
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletPanelItem(
    wallet: StoredWallet,
    isActive: Boolean,
    isSyncing: Boolean = false,
    lastFullSyncTime: Long? = null,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    layer2Enabled: Boolean = false,
    liquidLayer2Enabled: Boolean = layer2Enabled,
    sparkLayer2Enabled: Boolean = layer2Enabled,
    arkLayer2Enabled: Boolean = false,
    lightningNodeLayer2Enabled: Boolean = false,
    isLiquidEnabled: Boolean = false,
    isSparkEnabled: Boolean = false,
    isArkEnabled: Boolean = false,
    isLightningEnabled: Boolean = false,
    lightningTypeLabel: String? = null,
    lightningDetail: String? = null,
    lightningPort: String? = null,
    lightningMeta: String? = null,
    isLiquidWatchOnly: Boolean = false,
    isWalletLockAvailable: Boolean = false,
    onClick: () -> Unit,
    onSync: () -> Unit = {},
    onSetLiquidEnabled: (Boolean) -> Unit = {},
    onSetSparkEnabled: (Boolean) -> Unit = {},
    onSetArkEnabled: (Boolean) -> Unit = {},
    onSetLightningEnabled: (Boolean) -> Unit = {},
    onSetWalletLocked: (Boolean) -> Unit = {},
) {
    val liquidToggleEnabled = !wallet.isLocked && !isLiquidWatchOnly
    val liquidChecked = isLiquidWatchOnly || isLiquidEnabled
    val sparkToggleEnabled = !wallet.isLocked
    val arkToggleEnabled = !wallet.isLocked
    val lightningToggleEnabled = !wallet.isLocked
    val showWalletLockButton = isWalletLockAvailable || wallet.isLocked
    val lockedPrimaryTextColor = ErrorRed.copy(alpha = 0.85f)
    val lockedSecondaryTextColor = ErrorRed.copy(alpha = 0.6f)
    val showLiquidToggle =
        isLiquidWatchOnly ||
            (
                liquidLayer2Enabled &&
                    !wallet.isWatchOnly &&
                    wallet.derivationPath != "single" &&
                    wallet.seedFormat == SeedFormat.BIP39
            )
    val showSparkToggle =
        sparkLayer2Enabled &&
            !wallet.isWatchOnly &&
            wallet.derivationPath != "single" &&
            wallet.seedFormat == SeedFormat.BIP39
    val showArkToggle =
        arkLayer2Enabled &&
            !wallet.isWatchOnly &&
            wallet.derivationPath != "single" &&
            wallet.seedFormat == SeedFormat.BIP39
    // Lightning Node entries carry their own connection config; the toggle only
    // applies to them, mirroring Manage Wallets (F7).
    val showLightningToggle =
        lightningNodeLayer2Enabled && wallet.walletKind == WalletKind.LIGHTNING_NODE
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(IbisSpacing.RowRoomy),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Check indicator for active wallet
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = if (isActive) BitcoinOrange else Color.Transparent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showWalletLockButton) {
                        Box(
                            modifier = Modifier.size(28.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Icon(
                                imageVector = if (wallet.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription =
                                    if (wallet.isLocked) {
                                        stringResource(R.string.loc_6d48b5d9)
                                    } else {
                                        stringResource(R.string.loc_27bd3430)
                                    },
                                tint =
                                    if (wallet.isLocked) {
                                        lockedPrimaryTextColor
                                    } else {
                                        TextSecondary.copy(alpha = if (isWalletLockAvailable) 0.8f else 0.45f)
                                    },
                                modifier =
                                    Modifier
                                        .size(24.dp)
                                        .clickable(enabled = isWalletLockAvailable) {
                                            onSetWalletLocked(!wallet.isLocked)
                                        },
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                    }
                    Text(
                        text = wallet.name,
                        style =
                            MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        color =
                            if (wallet.isLocked) {
                                lockedPrimaryTextColor
                            } else if (isActive) {
                                BitcoinOrange
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val isWatchAddress = wallet.derivationPath == "single" && wallet.isWatchOnly
                    val isPrivateKey = wallet.derivationPath == "single" && !wallet.isWatchOnly
                    when {
                        wallet.walletKind == WalletKind.LIGHTNING_NODE -> Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = stringResource(R.string.ln_node_title),
                            tint = TextSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        isWatchAddress || wallet.isWatchOnly -> Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription =
                                if (isWatchAddress) {
                                    stringResource(R.string.loc_fd030147)
                                } else {
                                    stringResource(R.string.wallet_kind_watch_only)
                                },
                            tint =
                                if (wallet.isLocked) {
                                    lockedPrimaryTextColor
                                } else if (isActive) {
                                    BitcoinOrange
                                } else {
                                    TextSecondary
                                },
                            modifier = Modifier.size(14.dp),
                        )
                        else -> Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription =
                                if (isPrivateKey) {
                                    stringResource(R.string.wallet_kind_private_key)
                                } else {
                                    stringResource(R.string.loc_24d8d452)
                                },
                            tint =
                                if (wallet.isLocked) {
                                    lockedPrimaryTextColor
                                } else if (isActive) {
                                    BitcoinOrange
                                } else {
                                    TextSecondary
                                },
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                val walletKind = when {
                    wallet.walletKind == WalletKind.LIGHTNING_NODE -> stringResource(R.string.ln_node_title)
                    wallet.derivationPath == "single" && wallet.isWatchOnly ->
                        stringResource(R.string.loc_fd030147)
                    wallet.derivationPath == "single" && !wallet.isWatchOnly ->
                        stringResource(R.string.wallet_kind_private_key)
                    wallet.isWatchOnly -> stringResource(R.string.wallet_kind_watch_only)
                    else -> stringResource(R.string.loc_24d8d452)
                }
                val detailColor =
                    if (wallet.isLocked) {
                        lockedSecondaryTextColor
                    } else if (isActive) {
                        BitcoinOrange
                    } else {
                        TextSecondary
                    }
                val metaColor =
                    if (wallet.isLocked) {
                        lockedSecondaryTextColor
                    } else if (isActive) {
                        BitcoinOrange.copy(alpha = 0.9f)
                    } else {
                        TextTertiary
                    }
                Text(
                    text =
                        if (wallet.walletKind == WalletKind.LIGHTNING_NODE) {
                            val typeLabel = lightningTypeLabel ?: "Lightning"
                            "$typeLabel - $walletKind"
                        } else {
                            "${wallet.addressType.displayName} - $walletKind"
                        },
                    style = IbisText.rowMeta,
                    color = detailColor,
                )
                if (wallet.walletKind == WalletKind.LIGHTNING_NODE) {
                    lightningDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                        Text(
                            text = detail,
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                ),
                            color = metaColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    lightningPort?.takeIf { it.isNotBlank() }?.let { portLine ->
                        Text(
                            text = portLine,
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                ),
                            color = metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    lightningMeta?.takeIf { it.isNotBlank() }?.let { meta ->
                        Text(
                            text = meta,
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                ),
                            color = metaColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else if (
                    wallet.derivationPath != "single" &&
                    wallet.masterFingerprint != null
                ) {
                    Text(
                        text =
                        stringResource(
                            R.string.common_fingerprint_format,
                            wallet.masterFingerprint.orEmpty(),
                        ),
                        style = IbisText.rowSubtitle,
                        color = metaColor,
                    )
                }
                val syncText =
                    if (lastFullSyncTime != null) {
                        stringResource(
                            R.string.wallet_last_full_sync_format,
                            formatBalanceDate(lastFullSyncTime, dateFormat),
                        )
                    } else {
                        stringResource(R.string.common_never_synced)
                    }
                if (wallet.walletKind != WalletKind.LIGHTNING_NODE) {
                    Text(
                        text = syncText,
                        style = IbisText.rowSubtitle,
                        color = metaColor,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Full sync button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(DarkBackground.copy(alpha = 0.6f))
                        .clickable(enabled = !isSyncing) { onSync() }
                        .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.loc_f08db23b),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSyncing) TextSecondary.copy(alpha = 0.7f) else TextSecondary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = BitcoinOrange,
                        strokeWidth = 1.5.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = stringResource(R.string.loc_f08db23b),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (showLiquidToggle || showSparkToggle || showArkToggle || showLightningToggle) {
            Spacer(modifier = Modifier.height(8.dp))
            // Full-width row so all L2 toggles stay on one line.
            // Order matches Layer 2 settings - Ark → Spark → Liquid
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (showArkToggle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.ark_title),
                            modifier =
                                Modifier.clickable(enabled = arkToggleEnabled) {
                                    onSetArkEnabled(!isArkEnabled)
                                },
                            style = IbisText.rowSubtitle,
                            color =
                                if (wallet.isLocked) {
                                    lockedSecondaryTextColor
                                } else if (isArkEnabled) {
                                    ArkRust
                                } else {
                                    TextSecondary.copy(alpha = 0.8f)
                                },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SquareToggle(
                            checked = isArkEnabled,
                            onCheckedChange = onSetArkEnabled,
                            enabled = arkToggleEnabled,
                            checkedColor = ArkRust,
                            trackWidth = 36.dp,
                            trackHeight = 20.dp,
                            thumbSize = 14.dp,
                            thumbPadding = 3.dp,
                        )
                    }
                }
                if (showLightningToggle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.ln_node_title),
                            modifier =
                                Modifier.clickable(enabled = lightningToggleEnabled) {
                                    onSetLightningEnabled(!isLightningEnabled)
                                },
                            style = IbisText.rowSubtitle,
                            color =
                                if (wallet.isLocked) {
                                    lockedSecondaryTextColor
                                } else if (isLightningEnabled) {
                                    LightningYellow
                                } else {
                                    TextSecondary.copy(alpha = 0.8f)
                                },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SquareToggle(
                            checked = isLightningEnabled,
                            onCheckedChange = onSetLightningEnabled,
                            enabled = lightningToggleEnabled,
                            checkedColor = LightningYellow,
                            trackWidth = 36.dp,
                            trackHeight = 20.dp,
                            thumbSize = 14.dp,
                            thumbPadding = 3.dp,
                        )
                    }
                }
                if (showSparkToggle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.loc_85f5955f),
                            modifier =
                                Modifier.clickable(enabled = sparkToggleEnabled) {
                                    onSetSparkEnabled(!isSparkEnabled)
                                },
                            style = IbisText.rowSubtitle,
                            color =
                                if (wallet.isLocked) {
                                    lockedSecondaryTextColor
                                } else if (isSparkEnabled) {
                                    SparkPurple
                                } else {
                                    TextSecondary.copy(alpha = 0.8f)
                                },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SquareToggle(
                            checked = isSparkEnabled,
                            onCheckedChange = onSetSparkEnabled,
                            enabled = sparkToggleEnabled,
                            checkedColor = SparkPurple,
                            trackWidth = 36.dp,
                            trackHeight = 20.dp,
                            thumbSize = 14.dp,
                            thumbPadding = 3.dp,
                        )
                    }
                }
                if (showLiquidToggle) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.loc_22236665),
                            modifier =
                                Modifier.clickable(enabled = liquidToggleEnabled) {
                                    if (!isLiquidWatchOnly) {
                                        onSetLiquidEnabled(!liquidChecked)
                                    }
                                },
                            style = IbisText.rowSubtitle,
                            color =
                                if (liquidChecked) {
                                    LiquidTeal
                                } else if (wallet.isLocked) {
                                    lockedSecondaryTextColor
                                } else {
                                    TextSecondary.copy(alpha = 0.8f)
                                },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SquareToggle(
                            checked = liquidChecked,
                            onCheckedChange = { enabled ->
                                if (!isLiquidWatchOnly) {
                                    onSetLiquidEnabled(enabled)
                                }
                            },
                            enabled = liquidToggleEnabled,
                            checkedColor = LiquidTeal,
                            disabledCheckedColor = LiquidTeal,
                            trackWidth = 36.dp,
                            trackHeight = 20.dp,
                            thumbSize = 14.dp,
                            thumbPadding = 3.dp,
                        )
                    }
                }
            }
        }
    }
}