package github.aeonbtc.ibiswallet.ui.components.send

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/** One wallet UTXO consumed by a send, as rendered on the review sheet. */
data class ReviewInputLine(
    val outpoint: String,
    val amountText: String? = null,
)

/**
 * Header of the review input list: how many UTXOs the build consumes plus an
 * expand/collapse chevron on the same row.
 *
 * Call it directly under a review label (for example `Sending:`) so the count
 * sits immediately beneath it; the expanded rows are rendered separately with
 * [SendReviewInputsList] so they can use the full sheet width.
 */
@Composable
fun SendReviewInputsHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count <= 0) return
    Row(
        modifier = modifier.clickable(onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.send_review_inputs_count, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription =
                stringResource(
                    if (expanded) {
                        R.string.send_review_inputs_hide
                    } else {
                        R.string.send_review_inputs_show_all
                    },
                ),
            tint = TextSecondary,
            modifier =
                Modifier
                    .padding(start = IbisSpacing.Xs)
                    .size(16.dp),
        )
    }
}

/** Every input the transaction spends, each with the amount taken from it. */
@Composable
fun SendReviewInputsList(
    inputs: List<ReviewInputLine>,
    modifier: Modifier = Modifier,
) {
    if (inputs.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        inputs.forEach { input ->
            SendReviewInputRow(input = input)
        }
    }
}

/**
 * Standalone count with an expandable list, for review screens with no amount
 * row to hang the header under (for example a multi-recipient send).
 */
@Composable
fun SendReviewInputs(
    inputs: List<ReviewInputLine>,
    modifier: Modifier = Modifier,
) {
    if (inputs.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        SendReviewInputsHeader(
            count = inputs.size,
            expanded = expanded,
            onToggle = { expanded = !expanded },
            modifier = Modifier.padding(vertical = IbisSpacing.Xs),
        )
        if (expanded) {
            SendReviewInputsList(inputs = inputs)
        }
    }
}

@Composable
private fun SendReviewInputRow(input: ReviewInputLine) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = IbisSpacing.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = abbreviateReviewAddress(input.outpoint),
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = TextSecondary.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.weight(1f))
        input.amountText?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = IbisSpacing.Md),
            )
        }
    }
}
