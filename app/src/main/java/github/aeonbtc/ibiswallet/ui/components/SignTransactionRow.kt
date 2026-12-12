package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * "Sign transaction" confirmation row for the send review dialog.
 *
 * Checking it builds and signs the reviewed transaction; the Send button stays
 * disabled until it is checked. While [isSigning] the row shows a small spinner
 * and cannot be toggled. PSBT/PSET export lives in the review header
 * ([ReviewTransactionHeader]) instead of this row.
 *
 * The row spans the card width inside an accent-tinted outline (the same
 * acknowledgement treatment as the seed-phrase backup card) and flips to
 * [SuccessGreen] once the transaction is signed.
 */
@Composable
fun SignTransactionRow(
    checked: Boolean,
    enabled: Boolean,
    isSigning: Boolean,
    accentColor: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    val isActive = enabled || checked || isSigning
    val accent = if (isActive) accentColor else accentColor.copy(alpha = 0.5f)
    val outlineColor = if (checked) SuccessGreen else accent
    val containerColor = if (checked) SuccessGreen.copy(alpha = 0.12f) else accent.copy(alpha = 0.12f)
    val textColor = if (isActive) TextPrimary else TextSecondary.copy(alpha = 0.5f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, outlineColor),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = enabled) { onCheckedChange(!checked) }
                    .padding(horizontal = IbisSpacing.Md, vertical = IbisSpacing.Xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { if (enabled) onCheckedChange(it) },
                enabled = enabled,
                modifier = Modifier.scale(1.2f),
                colors =
                    CheckboxDefaults.colors(
                        checkedColor = accentColor,
                        uncheckedColor = TextSecondary,
                    ),
            )
            Text(
                text = stringResource(R.string.send_review_sign_transaction),
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.weight(1f),
            )
            if (isSigning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = accentColor,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(IbisSpacing.Md))
                Text(
                    text = stringResource(R.string.send_review_signing),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}
