package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.tor.formatTorBootstrappingLabel
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TorPurple

/**
 * Tor connection status indicator - colored dot + status text.
 * Reused for any onion-based source (fee, price, custom URL, Payjoin routing).
 */
@Composable
fun TorStatusIndicator(
    torStatus: TorStatus,
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.End,
    bootstrapProgress: Int? = null,
) {
    val torStatusColor =
        when (torStatus) {
            TorStatus.CONNECTED -> TorPurple
            TorStatus.CONNECTING, TorStatus.STARTING -> TorPurple.copy(alpha = 0.6f)
            TorStatus.ERROR -> ErrorRed
            TorStatus.DISCONNECTED, TorStatus.STOPPING -> TextSecondary
        }
    val torStatusText =
        when (torStatus) {
            TorStatus.CONNECTED -> stringResource(R.string.loc_892c0ce5)
            TorStatus.CONNECTING ->
                formatTorBootstrappingLabel(
                    stringResource(R.string.loc_1a2bbf31),
                    bootstrapProgress,
                )
            TorStatus.STARTING ->
                formatTorBootstrappingLabel(
                    stringResource(R.string.loc_a4c47a71),
                    bootstrapProgress,
                )
            TorStatus.ERROR -> stringResource(R.string.loc_27d8399b)
            TorStatus.DISCONNECTED, TorStatus.STOPPING -> stringResource(R.string.loc_d6353c61)
        }

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement,
    ) {
        Box(
            modifier =
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(torStatusColor),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = torStatusText,
            style = MaterialTheme.typography.bodySmall,
            color = torStatusColor,
        )
    }
}
