package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.WalletResult
import github.aeonbtc.ibiswallet.ui.components.CompactDropdownField
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisDropdownMenuItem
import github.aeonbtc.ibiswallet.ui.components.IbisFieldDefaults
import github.aeonbtc.ibiswallet.ui.components.QrScannerDialog
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.SecureClipboard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignMessageScreen(
    wallets: List<WalletInfo> = emptyList(),
    initialWalletId: String? = null,
    onBack: () -> Unit = {},
    onSign: (walletId: String, address: String, message: String) -> WalletResult<String> =
        { _, _, _ -> WalletResult.Error("Signing unavailable") },
) {
    val context = LocalContext.current
    val signableWallets = remember(wallets) { wallets.filter { it.canSignMessage() } }
    var selectedWalletId by remember(signableWallets) {
        mutableStateOf(
            signableWallets.firstOrNull { it.id == initialWalletId }?.id
                ?: signableWallets.firstOrNull { it.isActive }?.id
                ?: signableWallets.firstOrNull()?.id
                ?: "",
        )
    }
    val selectedWallet = signableWallets.firstOrNull { it.id == selectedWalletId }

    var walletMenuExpanded by remember { mutableStateOf(false) }
    var address by remember(selectedWalletId) { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    var scanTarget by remember { mutableStateOf<SignMessageScanTarget?>(null) }

    val applyAddressInput: (String) -> Unit = { input ->
        // Same normalization as the typed path: a scanned/pasted BIP21 URI becomes its address.
        address =
            try {
                parseBip21Uri(input).address
            } catch (_: IllegalArgumentException) {
                input
            }
        proof = ""
        error = null
    }

    val canSign = selectedWallet != null && address.isNotBlank() && message.isNotBlank()

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.loc_cdfc6e09),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tools_sign_message_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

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
                Text(
                    text = stringResource(R.string.sign_message_wallet),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(IbisFieldDefaults.LabelGap))
                ExposedDropdownMenuBox(
                    expanded = walletMenuExpanded,
                    onExpandedChange = { walletMenuExpanded = it },
                ) {
                    CompactDropdownField(
                        value = selectedWallet?.name ?: stringResource(R.string.sign_message_no_wallet),
                        expanded = walletMenuExpanded,
                        modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = walletMenuExpanded,
                        onDismissRequest = { walletMenuExpanded = false },
                    ) {
                        signableWallets.forEach { wallet ->
                            IbisDropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${wallet.name} (${wallet.typeDescription})",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                onClick = {
                                    selectedWalletId = wallet.id
                                    walletMenuExpanded = false
                                    proof = ""
                                    error = null
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                ToolField(
                    value = address,
                    onValueChange = {
                        address = it
                        proof = ""
                        error = null
                    },
                    title = stringResource(R.string.tools_field_address),
                    placeholder = stringResource(R.string.sign_message_address_placeholder),
                    onScan = { scanTarget = SignMessageScanTarget.ADDRESS },
                    onPaste = applyAddressInput,
                )

                Spacer(modifier = Modifier.height(12.dp))

                ToolField(
                    value = message,
                    onValueChange = {
                        message = it
                        proof = ""
                        error = null
                    },
                    title = stringResource(R.string.tools_field_message),
                    placeholder = stringResource(R.string.tools_field_message_placeholder),
                    singleLine = false,
                    minHeight = 96,
                    onScan = { scanTarget = SignMessageScanTarget.MESSAGE },
                    onPaste = {
                        message = it
                        proof = ""
                        error = null
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))

                IbisButton(
                    onClick = {
                        val wallet = selectedWallet ?: return@IbisButton
                        when (val result = onSign(wallet.id, address, message)) {
                            is WalletResult.Success -> {
                                proof = result.data
                                error = null
                            }
                            is WalletResult.Error -> {
                                proof = ""
                                error = result.message
                            }
                        }
                    },
                    enabled = canSign,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sign_message_action),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        if (error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ToolResultBanner(text = error!!, color = ErrorRed)
        }

        if (proof.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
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
                        Text(
                            text = stringResource(R.string.sign_message_result),
                            style = MaterialTheme.typography.labelLarge,
                            color = SuccessGreen,
                        )
                        IconButton(
                            onClick = {
                                SecureClipboard.copyAndScheduleClear(context, proof)
                                copied = true
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = stringResource(R.string.loc_ed8814bc),
                                tint = if (copied) SuccessGreen else BitcoinOrange,
                            )
                        }
                    }
                    Text(
                        text = proof,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (copied) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.loc_ad35e265),
                            style = MaterialTheme.typography.bodySmall,
                            color = SuccessGreen,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    scanTarget?.let { target ->
        QrScannerDialog(
            onCodeScanned = { scanned ->
                when (target) {
                    SignMessageScanTarget.ADDRESS -> applyAddressInput(scanned)
                    SignMessageScanTarget.MESSAGE -> {
                        message = scanned
                        proof = ""
                        error = null
                    }
                }
                scanTarget = null
            },
            onDismiss = { scanTarget = null },
        )
    }
}

/** Which field a scanned QR fills. */
private enum class SignMessageScanTarget { ADDRESS, MESSAGE }
