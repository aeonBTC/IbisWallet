package github.aeonbtc.ibiswallet.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Shared motion tokens for the whole app.
 *
 * Navigation transitions keep their own 300ms timing - screen changes read better
 * slightly slower than in-place state changes.
 */
object IbisMotion {
    /** Press and tap feedback. */
    const val TICK_MS = 120

    /** Color and shape swaps (selection, pills, toggles). */
    const val QUICK_MS = 180

    /** Enter / exit of small surfaces. */
    const val STANDARD_MS = 240

    /** Balance roll. Deliberately slow enough to read as a change, not a glitch. */
    const val COUNT_MS = 600

    /** How long a transient confirmation (for example "Up to date") stays up. */
    const val HOLD_MS = 1_800

    val tick: FiniteAnimationSpec<Float> = tween(TICK_MS, easing = FastOutSlowInEasing)

    val quick: FiniteAnimationSpec<Float> = tween(QUICK_MS, easing = FastOutSlowInEasing)

    val standard: FiniteAnimationSpec<Float> = tween(STANDARD_MS, easing = FastOutSlowInEasing)

    val count: FiniteAnimationSpec<Float> = tween(COUNT_MS, easing = FastOutSlowInEasing)

    /**
     * Selection, pills and toggle transitions. Springs read as modern; linear
     * tweens at 300ms read as 2019.
     */
    val settle: FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    /** Slightly bouncier spring for a surface that appears. */
    val pop: FiniteAnimationSpec<Float> =
        spring(dampingRatio = 0.70f, stiffness = Spring.StiffnessMedium)

    /** [settle] for non-[Float] targets such as [androidx.compose.ui.unit.Dp]. */
    fun <T> settleSpec(): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)

    /** [quick] for non-[Float] targets such as Color or IntOffset. */
    fun <T> quickSpec(): FiniteAnimationSpec<T> = tween(QUICK_MS, easing = FastOutSlowInEasing)

    /** [standard] for non-[Float] targets such as IntOffset or IntSize. */
    fun <T> standardSpec(): FiniteAnimationSpec<T> = tween(STANDARD_MS, easing = FastOutSlowInEasing)
}

/**
 * True when the user has turned system animations off.
 *
 * [Settings.Global.ANIMATOR_DURATION_SCALE] is 0 when "Remove animations" is set
 * in accessibility settings or the developer option is off. Every animation in
 * the app should snap to its end state in that case.
 */
fun animationsDisabled(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
