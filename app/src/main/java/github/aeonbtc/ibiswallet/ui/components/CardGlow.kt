package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.ui.theme.LocalIbisThemeColors

/**
 * The accent wash a pending or failed movement needs to read at a glance on a
 * history row. Draws the same diagonal gradient the layer balance cards use,
 * but at the theme's history-row glow alpha instead of the card wash alpha.
 * No-op when [color] is null, and the alpha shrinks on AMOLED so black stays
 * near-black.
 */
@Composable
fun Modifier.cardGlow(
    color: Color?,
    shape: Shape = RoundedCornerShape(8.dp),
): Modifier {
    if (color == null) return this
    val glowAlpha = LocalIbisThemeColors.current.historyRowGlowAlpha
    if (glowAlpha <= 0f) return this
    return this
        .clip(shape)
        .drawBehind {
            drawRect(
                brush =
                    Brush.linearGradient(
                        colors = listOf(color.copy(alpha = glowAlpha), Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.9f, size.height * 1.15f),
                    ),
            )
        }
}
