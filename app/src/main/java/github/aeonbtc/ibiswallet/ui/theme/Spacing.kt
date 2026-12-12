package github.aeonbtc.ibiswallet.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

/**
 * The app's spacing scale.
 *
 * Every gap in the UI should land on one of these steps. The scale is deliberately short so that
 * unrelated screens still share a rhythm:
 *
 * - [Xxs] 2dp - only inside a text run (a currency symbol plus its amount). Never between composables.
 * - [Xs] 4dp - the tightest legitimate gap: icon-to-badge, text-to-chip edge.
 * - [Sm] 6dp - label to its field, title to subtitle.
 * - [Md] 8dp - icon to its label, card to card, chip to chip.
 * - [Lg] 12dp - row to row inside a card, control to control.
 * - [Xl] 16dp - screen gutter, card padding, dialog padding, section padding.
 * - [Xxl] 24dp - section to section.
 *
 * Values such as 3, 5, 10, 14, 18 and 28 are not part of the scale; they read as noise when two
 * adjacent screens use different ones for the same job. Pick the nearest step instead.
 */
object IbisSpacing {
    val Xxs = 2.dp
    val Xs = 4.dp
    val Sm = 6.dp
    val Md = 8.dp
    val Lg = 12.dp
    val Xl = 16.dp
    val Xxl = 24.dp

    /** Left/right inset for screen content. */
    val ScreenGutter = Xl

    /** Inset between a card edge and its content. */
    val CardPadding = Xl

    /** Gap between sibling cards. */
    val CardGap = Md

    /** Gap between two sections of a screen. */
    val SectionGap = Xl

    /** Gap between an icon and the label it belongs to. */
    val IconLabelGap = Md

    /** Row presets - use one of these instead of inventing a horizontal/vertical pair. */
    val RowCompact = PaddingValues(horizontal = 8.dp, vertical = 6.dp)

    val RowStandard = PaddingValues(horizontal = 12.dp, vertical = 10.dp)

    val RowRoomy = PaddingValues(horizontal = 16.dp, vertical = 12.dp)

    /** Inset used inside dialogs (surface edge to content). */
    val DialogPadding = Xl

    /**
     * Vertical gap around the "── or ──" separator. Kept at 14dp deliberately:
     * tighter than a section gap, looser than the [Md] gap used between sibling
     * controls.
     */
    val OrDividerGap = 14.dp
}
