package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.animationsDisabled

private const val SHIMMER_CYCLE_MS = 1_200

/**
 * Drives the shimmer sweep.
 *
 * The value is only read inside [drawBehind] so the animation invalidates the
 * draw phase and never triggers recomposition. One transition is shared by all
 * skeletons inside a single composition scope.
 */
@Composable
private fun rememberSkeletonProgress(): State<Float> {
    val context = LocalContext.current
    return if (animationsDisabled(context)) {
        remember { mutableStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "skeleton").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(SHIMMER_CYCLE_MS, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "skeletonProgress",
        )
    }
}

/**
 * A grey placeholder block with a horizontal shimmer sweep.
 *
 * Sized by the caller to match the real content it stands in for, so nothing
 * reflows when data arrives.
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    val base = DarkSurfaceVariant
    val highlight = TextSecondary.copy(alpha = 0.16f)
    val progress = rememberSkeletonProgress()

    Box(
        modifier =
            modifier
                .clip(shape)
                .drawBehind {
                    val width = size.width
                    if (width <= 0f) return@drawBehind
                    val startX = -width + progress.value * width * 2f
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors = listOf(base, highlight, base),
                                start = Offset(startX, 0f),
                                end = Offset(startX + width, 0f),
                            ),
                    )
                },
    )
}

/** A single text-line placeholder. */
@Composable
fun SkeletonLine(
    modifier: Modifier = Modifier,
    height: Int = 12,
) {
    SkeletonBox(
        modifier = modifier.height(height.dp),
        shape = RoundedCornerShape(4.dp),
    )
}

/**
 * Placeholder rows shaped like a transaction history entry.
 *
 * Used while history is loading so the list does not jump into place later.
 */
@Composable
fun SkeletonHistoryList(
    modifier: Modifier = Modifier,
    rows: Int = 4,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(rows) { SkeletonHistoryRow() }
    }
}

@Composable
private fun SkeletonHistoryRow() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SkeletonBox(
                modifier = Modifier.size(34.dp),
                shape = RoundedCornerShape(8.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.42f), height = 14)
                SkeletonLine(modifier = Modifier.fillMaxWidth(0.28f), height = 11)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SkeletonBox(
                    modifier = Modifier.width(72.dp).height(14.dp),
                    shape = RoundedCornerShape(4.dp),
                )
                SkeletonBox(
                    modifier = Modifier.width(44.dp).height(11.dp),
                    shape = RoundedCornerShape(4.dp),
                )
            }
        }
    }
}
