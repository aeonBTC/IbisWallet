package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * Collapsible section header shared by the wallet-creation and swap/transfer screens.
 *
 * One style for every "Advanced options" style disclosure so the generate, import, duress and
 * multisig flows cannot drift apart: [MaterialTheme.typography.titleSmall] label, arrow at the
 * trailing edge, and a Collapse / Expand content description instead of a null one.
 * [enabled] = false keeps the header in place but stops it from toggling (for example while a
 * swap is locked or a review is being prepared).
 *
 * The row is filled with the muted surface variant and outlined, so a disclosure reads as a
 * tappable control instead of a section label. A [content] lambda is rendered inside that same
 * outline, so expanded controls stay within the subcard instead of hanging below it; callers keep
 * their own animation around the content. The 12dp above the box keeps it clear of the field
 * above; inside, the label and the arrow are inset 12dp, which lines the label up with the 12dp
 * indent the option fields use.
 */
@Composable
fun ExpandableSectionHeader(
    text: String,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp),
    content: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .clip(shape)
                .background(DarkSurfaceVariant.copy(alpha = 0.8f))
                .border(1.dp, BorderColor.copy(alpha = 0.7f), shape),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Icon(
                imageVector =
                    if (expanded) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                contentDescription =
                    stringResource(
                        if (expanded) R.string.loc_729b34d2 else R.string.loc_b47e7391,
                    ),
                tint = TextSecondary,
            )
        }
        content?.let { sectionContent ->
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(contentPadding),
            ) {
                sectionContent()
            }
        }
    }
}
