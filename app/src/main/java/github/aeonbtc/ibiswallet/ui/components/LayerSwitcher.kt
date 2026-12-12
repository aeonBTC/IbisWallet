package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.WalletLayer
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.IbisMotion
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.LiquidTeal
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Pill-style layer switcher with transfer/channels control in the center.
 * Layout - [ Layer 1 ] [ Swap | Channels ] [ Layer 2 ]
 * The container carries a static gray outline; each pill fills with a horizontal
 * gradient of its accent so the selected tab reads as a lit surface rather than a
 * flat block.
 *
 * [centerMode] = [LayerSwitcherCenterMode.SWAP] (default) or [LayerSwitcherCenterMode.CHANNELS]
 * for Lightning Node wallets (no L1↔L2 swap UI).
 */
enum class LayerSwitcherCenterMode {
    SWAP,
    CHANNELS,
}

/** Alpha at the trailing edge of a selected pill's gradient - the fill fades left to right. */
private const val PILL_GRADIENT_END_ALPHA = 0.70f

/** Corner radius of the pillbox container and its outline. */
private val CONTAINER_RADIUS = 24.dp

@Composable
fun LayerSwitcher(
    activeLayer: WalletLayer,
    onLayerSelected: (WalletLayer) -> Unit,
    modifier: Modifier = Modifier,
    isSwapSelected: Boolean = false,
    isSwapEnabled: Boolean = true,
    isLayer1Enabled: Boolean = true,
    isLayer2Enabled: Boolean = true,
    layer2Color: Color = LiquidTeal,
    layer2Label: String = stringResource(R.string.loc_2f73501f),
    centerMode: LayerSwitcherCenterMode = LayerSwitcherCenterMode.SWAP,
    onSwap: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var layerSwitchLocked by remember { mutableStateOf(false) }
    val containerShape = RoundedCornerShape(CONTAINER_RADIUS)

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(containerShape)
                .background(DarkSurfaceVariant)
                .border(width = 1.dp, color = BorderColor.copy(alpha = 0.5f), shape = containerShape)
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LayerPill(
                label = stringResource(R.string.loc_b67a01a5),
                isSelected = !isSwapSelected && activeLayer == WalletLayer.LAYER1,
                selectedColor = BitcoinOrange,
                enabled = isLayer1Enabled,
                onClick = {
                    if (isLayer1Enabled && !layerSwitchLocked &&
                        (isSwapSelected || activeLayer != WalletLayer.LAYER1)
                    ) {
                        layerSwitchLocked = true
                        onLayerSelected(WalletLayer.LAYER1)
                        scope.launch {
                            delay(250.milliseconds)
                            layerSwitchLocked = false
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.width(2.dp))
            when (centerMode) {
                LayerSwitcherCenterMode.CHANNELS ->
                    ChannelsPill(
                        isSelected = isSwapSelected,
                        enabled = isSwapEnabled || isSwapSelected,
                        layer2Accent = layer2Color,
                        onClick = onSwap,
                    )
                LayerSwitcherCenterMode.SWAP ->
                    SwapPill(
                        isSelected = isSwapSelected,
                        enabled = isSwapEnabled || isSwapSelected,
                        layer2Accent = layer2Color,
                        onClick = onSwap,
                    )
            }
            Spacer(modifier = Modifier.width(2.dp))
            LayerPill(
                label = layer2Label,
                isSelected = !isSwapSelected && activeLayer == WalletLayer.LAYER2,
                selectedColor = layer2Color,
                enabled = isLayer2Enabled,
                onClick = {
                    if (isLayer2Enabled && !layerSwitchLocked &&
                        (isSwapSelected || activeLayer != WalletLayer.LAYER2)
                    ) {
                        layerSwitchLocked = true
                        onLayerSelected(WalletLayer.LAYER2)
                        scope.launch {
                            delay(250.milliseconds)
                            layerSwitchLocked = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SwapPill(
    isSelected: Boolean,
    enabled: Boolean,
    layer2Accent: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val bgStart by animateColorAsState(
        targetValue =
            when {
                isSelected -> layer2Accent.copy(alpha = 0.36f)
                enabled -> TextSecondary.copy(alpha = 0.11f)
                else -> TextSecondary.copy(alpha = 0.05f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "BgStart",
    )
    val bgEnd by animateColorAsState(
        targetValue =
            when {
                isSelected -> layer2Accent.copy(alpha = 0.14f)
                enabled -> TextSecondary.copy(alpha = 0.04f)
                else -> TextSecondary.copy(alpha = 0.05f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "BgEnd",
    )
    val textColor by animateColorAsState(
        targetValue =
            when {
                isSelected -> TextPrimary
                enabled -> TextSecondary
                else -> TextSecondary.copy(alpha = 0.4f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "Text",
    )
    val borderColor by animateColorAsState(
        targetValue =
            when {
                isSelected -> layer2Accent.copy(alpha = 0.75f)
                enabled -> BorderColor.copy(alpha = 0.45f)
                else -> BorderColor.copy(alpha = 0.10f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "Border",
    )
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(bgStart, bgEnd)))
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.loc_85a12a5f),
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun ChannelsPill(
    isSelected: Boolean,
    enabled: Boolean,
    layer2Accent: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    val accent = if (layer2Accent == LiquidTeal) LightningYellow else layer2Accent
    val bgStart by animateColorAsState(
        targetValue =
            when {
                isSelected -> accent.copy(alpha = 0.36f)
                enabled -> TextSecondary.copy(alpha = 0.11f)
                else -> TextSecondary.copy(alpha = 0.05f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "BgStart",
    )
    val bgEnd by animateColorAsState(
        targetValue =
            when {
                isSelected -> accent.copy(alpha = 0.14f)
                enabled -> TextSecondary.copy(alpha = 0.04f)
                else -> TextSecondary.copy(alpha = 0.05f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "BgEnd",
    )
    val textColor by animateColorAsState(
        targetValue =
            when {
                isSelected -> TextPrimary
                enabled -> TextSecondary
                else -> TextSecondary.copy(alpha = 0.4f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "Text",
    )
    val borderColor by animateColorAsState(
        targetValue =
            when {
                isSelected -> accent.copy(alpha = 0.75f)
                enabled -> BorderColor.copy(alpha = 0.45f)
                else -> BorderColor.copy(alpha = 0.10f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "Border",
    )
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(bgStart, bgEnd)))
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Hub,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.ln_node_channels_title),
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}

@Composable
private fun LayerPill(
    label: String,
    isSelected: Boolean,
    selectedColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val bgStart by animateColorAsState(
        targetValue = if (isSelected) selectedColor else DarkSurfaceVariant,
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "BgStart",
    )
    val bgEnd by animateColorAsState(
        targetValue = if (isSelected) selectedColor.copy(alpha = PILL_GRADIENT_END_ALPHA) else DarkSurfaceVariant,
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "BgEnd",
    )
    val textColor by animateColorAsState(
        targetValue =
            when {
                isSelected -> TextPrimary
                enabled -> TextSecondary
                else -> TextSecondary.copy(alpha = 0.4f)
            },
        animationSpec = IbisMotion.settleSpec<Color>(),
        label = "Text",
    )

    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .widthIn(min = 76.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(bgStart, bgEnd)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 16.sp, lineHeight = 20.sp),
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
    }
}
