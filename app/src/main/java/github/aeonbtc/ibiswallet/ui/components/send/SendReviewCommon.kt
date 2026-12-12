package github.aeonbtc.ibiswallet.ui.components.send

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import github.aeonbtc.ibiswallet.ui.screens.formatFiat
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * Right-hand amount column of a transaction review: the value plus its fiat
 * equivalent. Shared so every rail's review renders amounts identically.
 */
@Composable
fun SendReviewValueColumn(
    primaryText: String,
    color: Color,
    subtext: String? = null,
    emphasize: Boolean = false,
) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = primaryText,
            style = if (emphasize) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = color,
        )
        subtext?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary.copy(alpha = 0.7f),
                textAlign = TextAlign.End,
            )
        }
    }
}

/** Fiat equivalent shown under a review amount, or null when there is nothing to show. */
fun reviewUsdSubtext(
    sats: Long,
    btcPrice: Double?,
    fiatCurrency: String,
    privacyMode: Boolean,
): String? {
    if (privacyMode || btcPrice == null || btcPrice <= 0.0) {
        return null
    }
    return formatFiat((sats.toDouble() / 100_000_000.0) * btcPrice, fiatCurrency)
}

/** Shortens an address for review rows, keeping the first and last 8 characters. */
fun abbreviateReviewAddress(
    address: String,
    leading: Int = 8,
    trailing: Int = 8,
): String {
    if (address.length <= leading + trailing + 3) {
        return address
    }
    return address.take(leading) + "..." + address.takeLast(trailing)
}
