package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * The small square filter toggle above a transaction history: filled with the rail accent
 * when selected, plain surface otherwise.
 *
 * [matchLayer1Style] selects the two variants that already existed. `true` is the Layer 1 and
 * Liquid look (20dp glyph, full-strength secondary tint, 0.16 alpha fill); `false` is the
 * Spark look (18dp glyph, 60% secondary tint, 0.18 alpha fill).
 */
@Composable
fun TransactionFilterButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    matchLayer1Style: Boolean = true,
) {
    val selectedAlpha = if (matchLayer1Style) 0.16f else 0.18f
    val unselectedTint = if (matchLayer1Style) TextSecondary else TextSecondary.copy(alpha = 0.6f)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isSelected) tint.copy(alpha = selectedAlpha) else DarkSurfaceVariant)
                .clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isSelected) tint else unselectedTint,
            modifier = Modifier.size(if (matchLayer1Style) 20.dp else 18.dp),
        )
    }
}
