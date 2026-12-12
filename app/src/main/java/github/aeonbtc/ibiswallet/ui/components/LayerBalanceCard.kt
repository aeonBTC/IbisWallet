package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.screens.formatAmount
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.IbisMotion
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.LocalIbisThemeColors
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import kotlin.math.roundToLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/** Masked amount shown on every balance surface when privacy mode is on. */
const val HIDDEN_AMOUNT = "****"

/**
 * Corner control geometry. Every tappable glyph on the card is centred in a
 * [BALANCE_TILE_SIZE] tile, so all four corners sit the same distance from the card edge.
 */
private val BALANCE_TILE_SIZE = 32.dp
private val BALANCE_GLYPH_SIZE = 24.dp

/** A secondary line under the fiat value, such as reserved or immature on-chain funds. */
@Immutable
data class BalanceSubLine(
    val text: String,
    val color: Color,
)

/**
 * Everything a layer balance card needs to render.
 *
 * [amountSats] is the primary spendable figure for the rail. [animationKey] is the
 * wallet id: changing it snaps the count-up so switching wallets never looks like a
 * payment landing. [glowColor] defaults to [accentColor]; a rail whose accent sits too
 * close to the card base (Spark) passes a brighter sibling so the wash still reads.
 */
@Immutable
data class LayerBalanceCardState(
    val amountSats: Long,
    val useSats: Boolean,
    val privacyMode: Boolean,
    val accentColor: Color,
    val glowColor: Color = accentColor,
    val fiatText: String? = null,
    val subLines: List<BalanceSubLine> = emptyList(),
    val isSyncEnabled: Boolean = true,
    val isSyncing: Boolean = false,
    val nfcLabel: String? = null,
    val nfcColor: Color = SuccessGreen,
    val heightDp: Int = 140,
    val animationKey: Any? = null,
)

/** Taps available on the balance card. */
@Immutable
data class LayerBalanceCardActions(
    val onToggleDenomination: () -> Unit,
    val onTogglePrivacy: () -> Unit,
    val onSync: () -> Unit,
    val onQuickReceive: () -> Unit,
    val onScan: () -> Unit,
    val privacyToggleEnabled: Boolean = true,
    val quickReceiveEnabled: Boolean = true,
    val scanEnabled: Boolean = true,
)

/**
 * The shared balance card for every rail.
 *
 * Layout is unchanged from the per-rail copies it replaces: privacy toggle top-left,
 * sync control top-right, NFC status centred, balance and fiat centred, quick receive
 * bottom-left, scanner bottom-right. What is new is that it is one implementation, so
 * motion, accent handling and sync feedback land on all six surfaces at once.
 */
@Composable
fun LayerBalanceCard(
    state: LayerBalanceCardState,
    actions: LayerBalanceCardActions,
    modifier: Modifier = Modifier,
) {
    val glowAlpha = LocalIbisThemeColors.current.cardGlowAlpha
    val cardShape = RoundedCornerShape(12.dp)

    Card(
        modifier =
            modifier
                .fillMaxWidth()
                .height(state.heightDp.dp),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .drawBehind {
                        if (glowAlpha <= 0f) return@drawBehind
                        drawRect(
                            brush =
                                Brush.linearGradient(
                                    colors =
                                        listOf(
                                            state.glowColor.copy(alpha = glowAlpha),
                                            Color.Transparent,
                                        ),
                                    start = Offset.Zero,
                                    end = Offset(size.width * 0.9f, size.height * 1.15f),
                                ),
                        )
                    }
                    .padding(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 32.dp)
                        .padding(bottom = 4.dp)
                        .align(Alignment.TopCenter),
            ) {
                PrivacyTile(
                    privacyMode = state.privacyMode,
                    accentColor = state.accentColor,
                    enabled = actions.privacyToggleEnabled,
                    onTogglePrivacy = actions.onTogglePrivacy,
                    modifier = Modifier.align(Alignment.CenterStart),
                )

                SyncChip(
                    isSyncing = state.isSyncing,
                    isEnabled = state.isSyncEnabled,
                    accentColor = state.accentColor,
                    onSync = actions.onSync,
                    modifier = Modifier.align(Alignment.CenterEnd),
                )

                state.nfcLabel?.let { label ->
                    NfcStatusIndicator(
                        label = label,
                        contentDescription = label,
                        modifier = Modifier.align(Alignment.Center),
                        color = state.nfcColor,
                    )
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                AnimatedBalanceAmount(
                    amountSats = state.amountSats,
                    useSats = state.useSats,
                    privacyMode = state.privacyMode,
                    animationKey = state.animationKey,
                    onClick = actions.onToggleDenomination,
                )
                state.fiatText?.let { fiat ->
                    Text(
                        text = fiat,
                        style = IbisText.rowTitleLarge,
                        color = TextSecondary,
                    )
                }
                state.subLines.forEachIndexed { index, line ->
                    Spacer(modifier = Modifier.height(if (index == 0) 4.dp else 2.dp))
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.bodySmall,
                        color = line.color,
                    )
                }
            }

            CardIconTile(
                icon = Icons.Default.QrCode,
                contentDescription = stringResource(R.string.loc_a397da3c),
                tint = state.accentColor,
                enabled = actions.quickReceiveEnabled,
                onClick = actions.onQuickReceive,
                modifier = Modifier.align(Alignment.BottomStart),
            )

            CardIconTile(
                icon = Icons.Default.QrCodeScanner,
                contentDescription = stringResource(R.string.loc_60129540),
                tint = state.accentColor,
                enabled = actions.scanEnabled,
                onClick = actions.onScan,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

/**
 * Balance with a rolling count-up.
 *
 * Sats are interpolated as [Double] progress over the previous and target values, so
 * large balances never lose integer precision the way a Float animation would.
 */
@Composable
private fun AnimatedBalanceAmount(
    amountSats: Long,
    useSats: Boolean,
    privacyMode: Boolean,
    animationKey: Any?,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val animate = !privacyMode && !github.aeonbtc.ibiswallet.ui.theme.animationsDisabled(context)

    val displayedSats =
        key(animationKey) {
            AnimatedSats(targetSats = amountSats, animate = animate)
        }

    BalanceAmountText(
        amountText =
            if (privacyMode) {
                HIDDEN_AMOUNT
            } else {
                formatAmount(displayedSats.toULong(), useSats)
            },
        showBtcSymbol = !privacyMode && !useSats,
        showSatsUnit = !privacyMode && useSats,
        onClick = onClick,
    )
}

@Composable
private fun AnimatedSats(
    targetSats: Long,
    animate: Boolean,
): Long {
    if (!animate) return targetSats

    var start by remember { mutableStateOf(targetSats) }
    var end by remember { mutableStateOf(targetSats) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(targetSats) {
        if (targetSats == end) return@LaunchedEffect
        start =
            if (progress.value >= 1f) {
                end
            } else {
                lerpSats(start, end, progress.value)
            }
        end = targetSats
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = IbisMotion.count)
    }

    return if (progress.value >= 1f) {
        end
    } else {
        lerpSats(start, end, progress.value)
    }
}

private fun lerpSats(
    from: Long,
    to: Long,
    fraction: Float,
): Long = (from + (to - from) * fraction.toDouble()).roundToLong()

@Composable
private fun PrivacyTile(
    privacyMode: Boolean,
    accentColor: Color,
    enabled: Boolean,
    onTogglePrivacy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(BALANCE_TILE_SIZE)
                .clip(RoundedCornerShape(6.dp))
                .pointerInput(privacyMode, enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        if (privacyMode) {
                            val releasedBeforeReveal =
                                withTimeoutOrNull(350L) {
                                    waitForUpOrCancellation()
                                } != null
                            if (!releasedBeforeReveal) {
                                onTogglePrivacy()
                                waitForUpOrCancellation()
                            }
                        } else {
                            waitForUpOrCancellation()?.let {
                                onTogglePrivacy()
                            }
                        }
                    }
                },
    ) {
        Icon(
            imageVector = if (privacyMode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
            contentDescription = stringResource(R.string.loc_990bb023),
            tint =
                when {
                    !enabled -> TextSecondary.copy(alpha = 0.35f)
                    privacyMode -> accentColor
                    else -> TextSecondary
                },
            modifier = Modifier.size(BALANCE_GLYPH_SIZE),
        )
    }
}

/**
 * Sync control that reports what is happening instead of only offering a tap.
 *
 * Idle shows the sync glyph, syncing shows a spinner and a label, and a completed
 * sync holds "Up to date" briefly before settling back to the glyph.
 */
@Composable
private fun SyncChip(
    isSyncing: Boolean,
    isEnabled: Boolean,
    accentColor: Color,
    onSync: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var justSynced by remember { mutableStateOf(false) }
    var observedSync by remember { mutableStateOf(false) }

    LaunchedEffect(isSyncing) {
        if (isSyncing) {
            observedSync = true
            justSynced = false
        } else if (observedSync) {
            observedSync = false
            justSynced = true
            delay(IbisMotion.HOLD_MS.toLong())
            justSynced = false
        }
    }

    val syncingLabel = stringResource(R.string.balance_sync_chip_syncing)

    AnimatedContent(
        targetState = when {
            isSyncing -> SyncChipState.Syncing
            justSynced -> SyncChipState.Done
            else -> SyncChipState.Idle
        },
        transitionSpec = {
            fadeIn(IbisMotion.quick) togetherWith fadeOut(IbisMotion.tick)
        },
        label = "layerSyncChip",
        modifier =
            modifier
                .heightIn(min = BALANCE_TILE_SIZE)
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = isEnabled, onClick = onSync),
    ) { chipState ->
        when (chipState) {
            SyncChipState.Idle ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(BALANCE_TILE_SIZE),
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = stringResource(R.string.loc_8c195a44),
                        tint =
                            if (isEnabled) {
                                TextSecondary
                            } else {
                                TextSecondary.copy(alpha = 0.3f)
                            },
                        modifier = Modifier.size(BALANCE_GLYPH_SIZE),
                    )
                }

            SyncChipState.Syncing ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier =
                        Modifier
                            .heightIn(min = BALANCE_TILE_SIZE)
                            .padding(horizontal = 8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = accentColor,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = syncingLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        maxLines = 1,
                    )
                }

            SyncChipState.Done ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(BALANCE_TILE_SIZE),
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.settings_update_status_uptodate),
                        tint = SuccessGreen,
                        modifier = Modifier.size(BALANCE_GLYPH_SIZE),
                    )
                }
        }
    }
}

private enum class SyncChipState {
    Idle,
    Syncing,
    Done,
}

@Composable
private fun CardIconTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(BALANCE_TILE_SIZE)
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = enabled, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(BALANCE_GLYPH_SIZE),
        )
    }
}

/** Small helper so call sites can build a [BalanceSubLine] without importing Color rules. */
fun warningSubLine(text: String): BalanceSubLine =
    BalanceSubLine(
        text = text,
        color = github.aeonbtc.ibiswallet.ui.theme.WarningYellow,
    )

fun secondarySubLine(text: String): BalanceSubLine =
    BalanceSubLine(
        text = text,
        color = TextSecondary,
    )

/** Convenience for the common "amount under the main balance" label. */
@Composable
fun balanceAmountLabel(
    sats: Long,
    useSats: Boolean,
    privacyMode: Boolean,
    unit: Boolean = true,
): String =
    if (privacyMode) {
        HIDDEN_AMOUNT
    } else {
        formatAmount(sats.toULong(), useSats, includeUnit = unit)
    }
