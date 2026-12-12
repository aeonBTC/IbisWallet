package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.ui.screens.formatTruncatedAddress
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * Read-only preview of a validated recipient address so the destination can be
 * checked before review - first and last 12 characters. Callers must only pass a
 * valid, non-blank address.
 */
@Composable
fun RecipientAddressPreview(
    address: String,
    modifier: Modifier = Modifier,
    topPadding: Dp = 6.dp,
) {
    val trimmed = address.trim()
    AnimatedVisibility(
        visible = trimmed.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        SelectionContainer {
            Text(
                text = formatTruncatedAddress(trimmed),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = TextSecondary,
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(top = topPadding),
            )
        }
    }
}

/** Rail badge shown beside a recipient address preview. */
@Composable
fun RecipientRailBadge(
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f),
        contentColor = tint,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(IbisSpacing.RowCompact),
        )
    }
}
