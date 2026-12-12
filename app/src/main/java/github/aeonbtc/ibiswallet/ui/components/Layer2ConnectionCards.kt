package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.SparkPurple
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.SparkWalletState
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
// Extracted from IbisWalletApp.kt: these cards only render the state they are given, so
// they belong next to the other shared components rather than inside the nav host.

@Composable
fun StatusDot(color: Color) {
    Box(
        modifier =
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(color),
    )
}

@Composable
fun HeaderSettingsCog(onClick: () -> Unit) {
    Icon(
        imageVector = Icons.Default.Settings,
        contentDescription = stringResource(R.string.loc_c79ab944),
        tint = TextSecondary,
        modifier =
            Modifier
                .size(18.dp)
                .clickable(onClick = onClick),
    )
}

@Composable
fun LightningNodeConnectionStatusCard(
    state: github.aeonbtc.ibiswallet.data.model.LightningNodeWalletState,
    walletName: String?,
    isConnected: Boolean,
    isConnecting: Boolean,
    onOpenSettings: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onCancelConnection: () -> Unit,
) {
    val statusColor =
        when {
            isConnecting -> BitcoinOrange
            isConnected -> SuccessGreen
            state.error != null -> ErrorRed
            else -> TextSecondary
        }
    val borderColor =
        when {
            isConnected -> SuccessGreen
            isConnecting -> BitcoinOrange
            else -> BorderColor
        }
    val transportType =
        when (state.connectionType) {
            github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.LND_REST -> "LND"
            github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.NWC -> "NWC"
            github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.CLN_REST -> "CLN"
            else -> null
        }
    val displayName =
        state.nodeAlias?.takeIf { it.isNotBlank() }
            ?: walletName
            ?: stringResource(R.string.ln_node_title)
    val host = state.host?.takeIf { it.isNotBlank() }
    val hasEndpoint = host != null || transportType != null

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
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = LightningYellow,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ln_node_pill_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    HeaderSettingsCog(onClick = onOpenSettings)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canConnect = hasEndpoint && !isConnected && !isConnecting
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (canConnect) BorderColor else statusColor,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .background(
                                    if (canConnect) {
                                        DarkBackground
                                    } else {
                                        statusColor.copy(alpha = 0.15f)
                                    },
                                )
                                .then(
                                    if (canConnect) {
                                        Modifier.clickable(onClick = onConnect)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = statusColor,
                                    strokeWidth = 1.5.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text =
                                    when {
                                        isConnecting -> stringResource(R.string.loc_066df953)
                                        isConnected -> stringResource(R.string.loc_98469a16)
                                        else -> stringResource(R.string.loc_bb72c083)
                                    },
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                            )
                        }
                    }

                    if (isConnected || isConnecting) {
                        Box(
                            modifier =
                                Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, ErrorRed, RoundedCornerShape(6.dp))
                                    .background(ErrorRed)
                                    .clickable(
                                        onClick =
                                            if (isConnecting) {
                                                onCancelConnection
                                            } else {
                                                onDisconnect
                                            },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription =
                                    if (isConnecting) {
                                        stringResource(R.string.loc_51bac044)
                                    } else {
                                        stringResource(R.string.loc_4f674841)
                                    },
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onError,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (hasEndpoint) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isConnected -> SuccessGreen.copy(alpha = 0.08f)
                                    isConnecting -> BitcoinOrange.copy(alpha = 0.08f)
                                    else -> DarkSurfaceVariant
                                },
                            )
                            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_3cf29f70),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.width(72.dp),
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        if (
                            state.connectionType ==
                            github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.LND_REST ||
                            state.connectionType ==
                            github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.CLN_REST
                        ) {
                            github.aeonbtc.ibiswallet.ui.screens.ProtocolBadge(useSsl = state.useTls)
                        } else if (transportType != null) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = LightningYellow.copy(alpha = 0.15f),
                                border =
                                    BorderStroke(
                                        1.dp,
                                        LightningYellow.copy(alpha = 0.4f),
                                    ),
                            ) {
                                Text(
                                    text = transportType,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LightningYellow,
                                    modifier =
                                        Modifier.padding(
                                            horizontal = 6.dp,
                                            vertical = 2.dp,
                                        ),
                                )
                            }
                        }
                        if (state.useTor) {
                            Spacer(modifier = Modifier.width(6.dp))
                            github.aeonbtc.ibiswallet.ui.screens.TorBadge()
                        }
                    }
                    host?.let {
                        github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                            label = stringResource(R.string.loc_77caa9b0),
                            value = it,
                            monospace = true,
                        )
                    }
                    state.port?.takeIf { it > 0 }?.let { port ->
                        github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                            label = stringResource(R.string.loc_475e06fd),
                            value = port.toString(),
                            monospace = true,
                        )
                    }
                    if (isConnected) {
                        state.nodeVersion?.takeIf { it.isNotBlank() }?.let { version ->
                            github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                                label = stringResource(R.string.loc_9d53bbd5),
                                value = version,
                            )
                        }
                        state.nodePubkey?.takeIf { it.isNotBlank() }?.let { pubkey ->
                            github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                                label = stringResource(R.string.ln_node_pubkey_label),
                                value = pubkey.take(20) + "â€¦",
                                monospace = true,
                            )
                        }
                    }
                }
                if (state.error != null && !isConnecting && !isConnected) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.loc_11c5bc85),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(stringResource(R.string.ln_node_setup_connection))
                }
            }
        }
    }
}

@Composable
fun SparkConnectionCard(
    sparkState: SparkWalletState,
    walletName: String?,
    hasActiveWallet: Boolean,
    isConnected: Boolean,
    isConnecting: Boolean,
    onOpenSettings: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onCancelConnection: () -> Unit,
) {
    val statusColor =
        when {
            isConnecting -> BitcoinOrange
            isConnected -> SuccessGreen
            sparkState.error != null -> ErrorRed
            else -> TextSecondary
        }
    val borderColor =
        when {
            isConnected -> SuccessGreen
            isConnecting -> BitcoinOrange
            else -> BorderColor
        }
    // Service / network identity - not the local wallet display name.
    val displayName = stringResource(R.string.spark_connection_server_name)
    val identity =
        sparkState.identityPubkey?.takeIf { it.isNotBlank() }
    val lightningAddress =
        sparkState.lightningAddress?.takeIf { it.isNotBlank() }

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
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(modifier = Modifier.size(22.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = size.minDimension * 0.46f
                        val innerRadius = size.minDimension * 0.18f
                        val starPath =
                            Path().apply {
                                for (index in 0 until 12) {
                                    val angle = Math.toRadians((index * 30 - 90).toDouble())
                                    val radius = if (index % 2 == 0) outerRadius else innerRadius
                                    val x = center.x + kotlin.math.cos(angle).toFloat() * radius
                                    val y = center.y + kotlin.math.sin(angle).toFloat() * radius
                                    if (index == 0) {
                                        moveTo(x, y)
                                    } else {
                                        lineTo(x, y)
                                    }
                                }
                                close()
                            }
                        drawPath(
                            path = starPath,
                            color = SparkPurple,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.loc_85f5955f),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    HeaderSettingsCog(onClick = onOpenSettings)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val canConnect = hasActiveWallet && !isConnected && !isConnecting
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (canConnect) BorderColor else statusColor,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .background(
                                    if (canConnect) {
                                        DarkBackground
                                    } else {
                                        statusColor.copy(alpha = 0.15f)
                                    },
                                )
                                .then(
                                    if (canConnect) {
                                        Modifier.clickable(onClick = onConnect)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(12.dp),
                                    color = statusColor,
                                    strokeWidth = 1.5.dp,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text =
                                    when {
                                        isConnecting -> stringResource(R.string.loc_066df953)
                                        isConnected -> stringResource(R.string.loc_98469a16)
                                        else -> stringResource(R.string.loc_bb72c083)
                                    },
                                style = MaterialTheme.typography.labelMedium,
                                color = statusColor,
                            )
                        }
                    }

                    if (isConnected || isConnecting) {
                        Box(
                            modifier =
                                Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, ErrorRed, RoundedCornerShape(6.dp))
                                    .background(ErrorRed)
                                    .clickable(
                                        onClick =
                                            if (isConnecting) {
                                                onCancelConnection
                                            } else {
                                                onDisconnect
                                            },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription =
                                    if (isConnecting) {
                                        stringResource(R.string.loc_51bac044)
                                    } else {
                                        stringResource(R.string.loc_4f674841)
                                    },
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onError,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isConnected -> SuccessGreen.copy(alpha = 0.08f)
                                isConnecting -> BitcoinOrange.copy(alpha = 0.08f)
                                else -> DarkSurfaceVariant
                            },
                        )
                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.loc_3cf29f70),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.width(72.dp),
                    )
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    github.aeonbtc.ibiswallet.ui.screens.ProtocolBadge(useSsl = true)
                }
                github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                    label = stringResource(R.string.spark_connection_backend_label) + ":",
                    value = stringResource(R.string.spark_connection_backend_value),
                )
                if (isConnected) {
                    identity?.let { pubkey ->
                        github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                            label = stringResource(R.string.spark_connection_identity_label) + ":",
                            value = pubkey,
                            monospace = true,
                            fullValue = true,
                        )
                    }
                    lightningAddress?.let { address ->
                        github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                            label = stringResource(R.string.loc_42429685) + ":",
                            value = address,
                        )
                    }
                }
            }

            if (sparkState.error != null && !isConnecting && !isConnected) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.loc_11c5bc85),
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }
        }
    }
}

