package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * Compact read-only dropdown field with proper text alignment (no clipping).
 *
 * [subtitle] adds a second, muted line under the value (same 13sp / secondary styling as
 * [DropdownOptionText]). Only the dropdowns whose options need more than a label use it, so the
 * single-line field stays at the 40dp height that lines up with [IbisTextField].
 */
@Composable
fun CompactDropdownField(
    value: String,
    expanded: Boolean,
    modifier: Modifier = Modifier,
    dense: Boolean = false,
    subtitle: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onChevronClick: (() -> Unit)? = null,
) {
    val horizontalPadding = if (dense) 10.dp else 12.dp
    val verticalPadding = if (dense) 7.dp else 10.dp
    val textSize = if (dense) 14.sp else 15.sp
    val subtitleSize = if (dense) 11.sp else 13.sp
    val iconSize = if (dense) 18.dp else 20.dp
    val borderModifier =
        Modifier
            .fillMaxWidth()
            .border(1.dp, if (expanded) BitcoinOrange else BorderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = horizontalPadding, vertical = verticalPadding)

    if (trailingContent == null) {
        Row(
            modifier = modifier.then(borderModifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompactDropdownFieldValue(
                value = value,
                subtitle = subtitle,
                textSize = textSize,
                subtitleSize = subtitleSize,
                modifier = Modifier.weight(1f),
            )
            DropdownChevron(iconSize = iconSize)
        }
    } else {
        Row(
            modifier = borderModifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Keep the menu anchor on the value only. The trailing toggle must not sit
            // inside it, or Material opens the menu before the toggle sees the tap.
            Row(
                modifier = modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompactDropdownFieldValue(
                    value = value,
                    subtitle = subtitle,
                    textSize = textSize,
                    subtitleSize = subtitleSize,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            trailingContent()
            Spacer(modifier = Modifier.width(4.dp))
            DropdownChevron(
                iconSize = iconSize,
                onClick = onChevronClick,
            )
        }
    }
}

@Composable
private fun CompactDropdownFieldValue(
    value: String,
    subtitle: String?,
    textSize: TextUnit,
    subtitleSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = TextStyle(fontSize = textSize),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = TextStyle(fontSize = subtitleSize),
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DropdownChevron(
    iconSize: Dp,
    onClick: (() -> Unit)? = null,
) {
    if (onClick == null) {
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(iconSize),
        )
    } else {
        Box(
            modifier =
                Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
fun DropdownOptionText(
    title: String,
    subtitle: String,
    selected: Boolean,
    tag: String? = null,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = TextStyle(fontSize = 15.sp),
                color = if (selected) BitcoinOrange else MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (!tag.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(6.dp))
                DropdownOptionTag(label = tag)
            }
        }
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = TextStyle(fontSize = 13.sp),
                color = TextSecondary,
            )
        }
    }
}

/** Compact capability chip shown beside a dropdown option's title. */
@Composable
private fun DropdownOptionTag(label: String) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(3.dp))
                .background(BitcoinOrange.copy(alpha = 0.16f))
                .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = BitcoinOrange,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * Compact [androidx.compose.material3.DropdownMenuItem].
 *
 * Material fixes every menu row at 48dp and adds no vertical padding of its own, so a one-line
 * option (about 20dp of text) floats in ~28dp of air and a long list feels sparse. The height cap is
 * the only lever - Material applies `sizeIn(minHeight = 48.dp)` inside the item, so an incoming max
 * constraint is what tightens it. [twoLine] keeps the extra room only for rows that render a subtitle.
 */
@Composable
fun IbisDropdownMenuItem(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    twoLine: Boolean = false,
) {
    DropdownMenuItem(
        text = text,
        onClick = onClick,
        modifier = modifier.heightIn(max = if (twoLine) 44.dp else 40.dp),
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
    )
}