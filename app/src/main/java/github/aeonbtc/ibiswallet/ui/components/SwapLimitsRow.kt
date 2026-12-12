package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * Liquid-style "Min: ... / Max: ..." row shared by the transfer screens.
 * Slightly larger than bodySmall so the bounds read without changing padding.
 */
@Composable
fun SwapLimitsRow(
    minText: String,
    maxText: String,
    modifier: Modifier = Modifier,
    minHighlighted: Boolean = false,
    maxHighlighted: Boolean = false,
    loading: Boolean = false,
) {
    val style = IbisText.rowSubtitle
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            LoadingLimit(labelRes = R.string.swap_min_format, style = style)
            LoadingLimit(labelRes = R.string.swap_max_format, style = style)
        } else {
            Text(
                text = stringResource(R.string.swap_min_format, minText),
                style = style,
                color = if (minHighlighted) ErrorRed else TextSecondary,
            )
            Text(
                text = stringResource(R.string.swap_max_format, maxText),
                style = style,
                color = if (maxHighlighted) ErrorRed else TextSecondary,
            )
        }
    }
}

@Composable
private fun LoadingLimit(
    labelRes: Int,
    style: TextStyle,
) {
    val transition = rememberInfiniteTransition(label = "swap_limits_loading")
    val dots by transition.animateFloat(
        initialValue = 1f,
        targetValue = 4f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "dots",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(labelRes, ""),
            style = style,
            color = TextSecondary,
        )
        // Fixed-width dot area so only the dots change, never the label position.
        Box(
            modifier = Modifier.width(16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = ".".repeat(dots.toInt().coerceAtMost(3)),
                style = style,
                color = TextSecondary,
            )
        }
    }
}
