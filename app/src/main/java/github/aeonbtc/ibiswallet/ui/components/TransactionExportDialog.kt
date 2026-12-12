package github.aeonbtc.ibiswallet.ui.components

import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.SecureClipboard
import kotlinx.coroutines.CancellationException

enum class TransactionExportFormat {
    PSBT,
    PSET,
}

/**
 * QR/file export for the unsigned and signed forms of a reviewed transaction.
 *
 * [loadUnsigned] is invoked once per dialog open and may build the unsigned
 * PSBT/PSET on demand. [signedBase64] is null until the user has signed.
 */
@Composable
fun TransactionExportDialog(
    format: TransactionExportFormat,
    loadUnsigned: suspend () -> String?,
    signedBase64: String?,
    accentColor: Color,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val mainActivity = context as? MainActivity
    val qrDensity = remember { SecureStorage.getInstance(context).getPsbtQrDensity() }
    var selectedSigned by remember { mutableStateOf(false) }
    var unsignedBase64 by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            unsignedBase64 = loadUnsigned()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loadFailed = true
            if (signedBase64 != null) selectedSigned = true
        } finally {
            isLoading = false
        }
    }

    val selectedBase64 = if (selectedSigned) signedBase64 else unsignedBase64
    val currentBase64 by rememberUpdatedState(selectedBase64)
    val fileSuffix = if (format == TransactionExportFormat.PSBT) "psbt" else "pset"
    val copiedToast =
        stringResource(
            if (format == TransactionExportFormat.PSBT) {
                R.string.sign_copied_toast
            } else {
                R.string.loc_pset_copied
            },
        )
    val savedToast =
        stringResource(
            if (format == TransactionExportFormat.PSBT) {
                R.string.sign_saved_toast
            } else {
                R.string.loc_pset_saved
            },
        )
    val saveFailedToast =
        stringResource(
            if (format == TransactionExportFormat.PSBT) {
                R.string.sign_save_failed_toast
            } else {
                R.string.loc_pset_save_failed
            },
        )

    val saveLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        ) { uri: Uri? ->
            val data = currentBase64
            if (uri != null && data != null) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(Base64.decode(data, Base64.DEFAULT))
                    }
                    Toast.makeText(context, savedToast, Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    Toast.makeText(context, saveFailedToast, Toast.LENGTH_SHORT).show()
                }
            }
        }

    ScrollableDialogSurface(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        actions = {
            IbisButton(
                onClick = onDismiss,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.loc_51bac044), style = MaterialTheme.typography.titleMedium)
            }
        },
    ) {
        Text(
            text = stringResource(R.string.send_export_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            TransactionExportChoice(
                text = stringResource(R.string.send_export_unsigned),
                selected = !selectedSigned,
                enabled = unsignedBase64 != null || isLoading,
                accentColor = accentColor,
                onClick = { selectedSigned = false },
            )
            TransactionExportChoice(
                text = stringResource(R.string.send_export_signed),
                selected = selectedSigned,
                enabled = signedBase64 != null,
                accentColor = accentColor,
                onClick = { selectedSigned = true },
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            selectedSigned && signedBase64 == null -> {
                Text(
                    text = stringResource(R.string.send_review_sign_transaction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            isLoading && !selectedSigned -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = accentColor,
                        strokeWidth = 2.dp,
                    )
                }
            }
            loadFailed && !selectedSigned && unsignedBase64 == null -> {
                Text(
                    text = stringResource(R.string.send_export_build_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
            selectedBase64 != null -> {
                val data = selectedBase64
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    val exportQrSize = if (maxWidth > 32.dp) maxWidth - 32.dp else maxWidth
                    val encodingPlan =
                        rememberAnimatedQrEncodingPlan(
                            dataBase64 = data,
                            density = qrDensity,
                            exportProfile =
                                if (format == TransactionExportFormat.PSBT) {
                                    AnimatedQrExportProfile.BITCOIN_PSBT
                                } else {
                                    AnimatedQrExportProfile.LIQUID_PSET
                                },
                        )
                    if (encodingPlan != null) {
                        AnimatedQrCode(
                            encodingPlan = encodingPlan,
                            qrSize = exportQrSize,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.loc_fb52d8a9),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
            else -> {
                Text(
                    text = stringResource(R.string.send_export_build_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            OutlinedButton(
                onClick = {
                    mainActivity?.skipNextBackgroundLockForActivityResult()
                    saveLauncher.launch(
                        if (selectedSigned) {
                            "signed.$fileSuffix"
                        } else {
                            "unsigned.$fileSuffix"
                        },
                    )
                },
                enabled = selectedBase64 != null,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderColor),
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = TextSecondary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.loc_aa3edbf6),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = {
                    selectedBase64?.let { data ->
                        SecureClipboard.copyAndScheduleClear(context, data)
                        Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = selectedBase64 != null,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderColor),
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = TextSecondary,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.loc_02e71d7c),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun TransactionExportChoice(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors =
            ButtonDefaults.textButtonColors(
                contentColor = if (selected) accentColor else TextSecondary,
            ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
