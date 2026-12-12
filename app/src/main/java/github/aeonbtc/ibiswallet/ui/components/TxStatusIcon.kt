package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed

/**
 * Compact state mark rendered in front of a history amount: a timer while the
 * movement is pending and a circled cross when it failed. Cards use these
 * marks instead of a text badge under the amount.
 */
@Composable
fun TxPendingIcon(
    modifier: Modifier = Modifier,
    tint: Color = BitcoinOrange,
    iconSize: Dp = 15.dp,
) {
    TxStatusMarkIcon(
        icon = Icons.Outlined.Timer,
        contentDescription = stringResource(R.string.loc_1b684325),
        tint = tint,
        iconSize = iconSize,
        modifier = modifier,
    )
}

@Composable
fun TxFailedIcon(
    modifier: Modifier = Modifier,
    tint: Color = ErrorRed,
    iconSize: Dp = 15.dp,
) {
    TxStatusMarkIcon(
        icon = Icons.Outlined.Cancel,
        contentDescription = stringResource(R.string.ln_node_status_failed),
        tint = tint,
        iconSize = iconSize,
        modifier = modifier,
    )
}

@Composable
private fun TxStatusMarkIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(iconSize),
    )
}
