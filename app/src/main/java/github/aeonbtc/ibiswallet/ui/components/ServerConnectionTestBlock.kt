package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.ServerConnectionTest
import github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * "Test connection" action for the electrum server dialogs.
 *
 * Before a test it is a full-width button; once a verdict exists the button is
 * replaced by the result itself, with a refresh control in the server-info card
 * so the probe can be repeated without editing a field. Shared by the Layer 1
 * and Liquid dialogs so both stay identical; only [accentColor] differs.
 */
@Composable
fun ServerConnectionTestBlock(
    result: ServerConnectionTest?,
    isTesting: Boolean,
    enabled: Boolean,
    accentColor: Color,
    address: String,
    port: String,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (result == null) {
            OutlinedButton(
                onClick = onTest,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                enabled = enabled && !isTesting,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, if (enabled) accentColor.copy(alpha = 0.5f) else BorderColor),
                colors =
                    ButtonDefaults.outlinedButtonColors(
                        contentColor = accentColor,
                        disabledContentColor = TextSecondary,
                    ),
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accentColor,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.server_test_testing),
                        style = MaterialTheme.typography.titleMedium,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.server_test_button),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        } else {
            when (result) {
                is ServerConnectionTest.Success -> SuccessResult(
                    result = result,
                    address = address,
                    port = port,
                    isTesting = isTesting,
                    enabled = enabled,
                    accentColor = accentColor,
                    onRetest = onTest,
                )

                is ServerConnectionTest.Failure -> FailureResult(
                    result = result,
                    isTesting = isTesting,
                    enabled = enabled,
                    accentColor = accentColor,
                    onRetest = onTest,
                )
            }
        }
    }
}

@Composable
private fun SuccessResult(
    result: ServerConnectionTest.Success,
    address: String,
    port: String,
    isTesting: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onRetest: () -> Unit,
) {
    if (isTesting) {
        // Retest in flight - the status reads live instead of a stale "Connected".
        Text(
            text = stringResource(R.string.server_test_connecting),
            style = MaterialTheme.typography.bodySmall,
            color = accentColor,
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.server_test_connected),
                style = MaterialTheme.typography.bodySmall,
                color = SuccessGreen,
            )
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    // Inset card mirroring the server status window. The refresh control sits in
    // the top-right corner; while a retest runs it becomes the spinner in place.
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = DarkSurfaceVariant,
        border = BorderStroke(1.dp, BorderColor),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier =
                    Modifier.padding(
                        start = 12.dp,
                        top = 10.dp,
                        end = 40.dp,
                        bottom = 10.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ServerDetailRow(
                    label = stringResource(R.string.loc_77caa9b0),
                    value = address,
                    monospace = true,
                )
                ServerDetailRow(
                    label = stringResource(R.string.loc_475e06fd),
                    value = port,
                    monospace = true,
                )
                result.version?.let { version ->
                    ServerDetailRow(
                        label = stringResource(R.string.loc_9d53bbd5),
                        value = version,
                    )
                }
                result.blockHeight?.takeIf { it > 0 }?.let { height ->
                    ServerDetailRow(
                        label = stringResource(R.string.loc_c641697a),
                        value = "%,d".format(height),
                    )
                }
            }
            RetestControl(
                isTesting = isTesting,
                enabled = enabled,
                accentColor = accentColor,
                onRetest = onRetest,
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp),
            )
        }
    }
    if (result.certificatePending) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.server_test_certificate_pending),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun FailureResult(
    result: ServerConnectionTest.Failure,
    isTesting: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onRetest: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            if (isTesting) {
                Text(
                    text = stringResource(R.string.server_test_connecting),
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor,
                )
            } else {
                Text(
                    text =
                        when (result.kind) {
                            ServerConnectionTest.Failure.Kind.CERTIFICATE_MISMATCH ->
                                stringResource(R.string.server_test_certificate_changed)
                            ServerConnectionTest.Failure.Kind.TOR_UNAVAILABLE ->
                                stringResource(R.string.server_test_tor_unavailable)
                            ServerConnectionTest.Failure.Kind.TRANSPORT ->
                                stringResource(R.string.loc_11c5bc85)
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
                if (result.kind == ServerConnectionTest.Failure.Kind.TRANSPORT) {
                    result.detail?.let { detail ->
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
        RetestControl(
            isTesting = isTesting,
            enabled = enabled,
            accentColor = accentColor,
            onRetest = onRetest,
        )
    }
}

@Composable
private fun RetestControl(
    isTesting: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onRetest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .size(32.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(enabled = enabled && !isTesting, onClick = onRetest),
        contentAlignment = Alignment.Center,
    ) {
        if (isTesting) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = accentColor,
            )
        } else {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = stringResource(R.string.server_test_button),
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
