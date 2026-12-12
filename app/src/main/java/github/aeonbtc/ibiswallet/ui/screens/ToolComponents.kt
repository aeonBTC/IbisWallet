package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.components.IbisFieldDefaults
import github.aeonbtc.ibiswallet.ui.components.IbisFieldLabel
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.fieldCornerInset
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

@Composable
internal fun ToolField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    monospace: Boolean = false,
    singleLine: Boolean = true,
    minHeight: Int = 0,
    placeholder: String? = null,
    onScan: (() -> Unit)? = null,
    onPaste: ((String) -> Unit)? = null,
) {
    val pasteHandler = onPaste ?: onValueChange
    val fieldModifier =
        Modifier
            .fillMaxWidth()
            .then(if (minHeight > 0) Modifier.heightIn(min = minHeight.dp) else Modifier)

    val textStyle =
        if (monospace) {
            MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
        } else {
            MaterialTheme.typography.bodyMedium
        }
    val fieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BitcoinOrange,
            unfocusedBorderColor = BorderColor,
            cursorColor = BitcoinOrange,
        )

    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            IbisFieldLabel(title)
            Spacer(modifier = Modifier.height(IbisFieldDefaults.LabelGap))
        }
        if (singleLine) {
            IbisTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = fieldModifier,
                singleLine = true,
                textStyle = textStyle,
                placeholder =
                    placeholder?.let { hint ->
                        {
                            ToolFieldPlaceholder(hint, singleLine = true)
                        }
                    },
                shape = RoundedCornerShape(8.dp),
                trailingIcon =
                    if (onScan != null) {
                        {
                            ScanPasteIcons(
                                onScan = onScan,
                                onPaste = pasteHandler,
                                tint = BitcoinOrange,
                                scanContentDescription = stringResource(R.string.sign_scan_qr),
                            )
                        }
                    } else {
                        null
                    },
                colors = fieldColors,
            )
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                IbisTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = fieldModifier,
                    singleLine = false,
                    textStyle = textStyle,
                    placeholder =
                        placeholder?.let { hint ->
                            {
                                ToolFieldPlaceholder(hint, singleLine = false)
                            }
                        },
                    shape = RoundedCornerShape(8.dp),
                    colors = fieldColors,
                )
                onScan?.let { scan ->
                    ScanPasteIcons(
                        onScan = scan,
                        onPaste = pasteHandler,
                        tint = BitcoinOrange,
                        scanContentDescription = stringResource(R.string.sign_scan_qr),
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .fieldCornerInset(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolFieldPlaceholder(
    hint: String,
    singleLine: Boolean,
) {
    Text(
        text = hint,
        // Same hint size as every other field (16sp body).
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary.copy(alpha = 0.5f),
        maxLines = if (singleLine) 1 else Int.MAX_VALUE,
        overflow = if (singleLine) TextOverflow.Ellipsis else TextOverflow.Clip,
    )
}

@Composable
internal fun ToolResultBanner(
    text: String,
    color: Color,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = color,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
internal fun ToolDetailRow(
    label: String,
    value: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.width(96.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun ToolDetailCard(
    title: String,
    rows: List<Pair<String, String>>,
) {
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
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(8.dp))
            rows.forEach { (label, value) ->
                ToolDetailRow(label = label, value = value)
            }
        }
    }
}
