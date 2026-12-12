package github.aeonbtc.ibiswallet.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.util.QrFormatParser

private const val MAX_SUGGESTIONS = 4
private val SuggestionPanelMaxWidth = 320.dp

/**
 * Floating BIP39 word suggestions for the word at the cursor.
 *
 * Suggestions render in a popup centered in the area above the keyboard instead of inline
 * below the field, so they stay visible and tappable without scrolling the seed form.
 *
 * @param input Current field contents.
 * @param cursorPosition Cursor offset into [input]; null means end-of-text. Suggestions are
 *   computed for the word containing the cursor and completion replaces that whole word,
 *   so editing a mid-phrase word works (M1).
 * @param enabled Master switch for callers that can rule out BIP39 entry (e.g. an Electrum
 *   seed already detected in the polyglot import field).
 * @param wordlist BIP39 wordlist for the active language.
 * @param isFieldFocused Whether the seed field currently owns focus. Suggestions are hidden
 *   as soon as focus leaves the field.
 * @param onWordSelected Receives the completed input and the new cursor position.
 */
@Composable
fun Bip39SuggestionOverlay(
    input: String,
    wordlist: List<String>,
    isFieldFocused: Boolean,
    onWordSelected: (completedInput: String, cursor: Int) -> Unit,
    cursorPosition: Int? = null,
    enabled: Boolean = true,
) {
    val cursor = (cursorPosition ?: input.length).coerceIn(0, input.length)
    val span = remember(input, cursor) { QrFormatParser.seedWordSpanAt(input, cursor) }
    val spanText = remember(input, span) { input.substring(span.first, span.second) }
    val prefix = remember(input, span, cursor) { input.substring(span.first, cursor) }

    val suggestions =
        remember(prefix, spanText, wordlist, enabled) {
            if (enabled) {
                bip39Suggestions(wordlist, prefix, spanText, MAX_SUGGESTIONS)
            } else {
                emptyList()
            }
        }

    if (!isFieldFocused || suggestions.isEmpty()) return

    // Back dismisses the suggestions (by leaving the field) instead of popping the
    // screen and discarding the typed seed (L5).
    val focusManager = LocalFocusManager.current
    BackHandler { focusManager.clearFocus() }

    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val containerSize = LocalWindowInfo.current.containerSize
    val positionProvider =
        remember(imeBottomPx, containerSize) {
            CenteredPopupPositionProvider(
                center =
                    IntOffset(
                        x = containerSize.width / 2,
                        y = (containerSize.height - imeBottomPx).coerceAtLeast(0) / 2,
                    ),
            )
        }

    Popup(
        popupPositionProvider = positionProvider,
        properties =
            PopupProperties(
                focusable = false,
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .widthIn(max = SuggestionPanelMaxWidth)
                    .clip(RoundedCornerShape(12.dp))
                    .background(DarkCard)
                    .border(
                        border = BorderStroke(1.dp, BorderColor),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .padding(12.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestions.forEach { word ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(DarkSurfaceVariant)
                                .border(
                                    border = BorderStroke(1.dp, BorderColor),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable {
                                    val (completed, newCursor) =
                                        QrFormatParser.completeSeedWordAt(input, cursor, word)
                                    onWordSelected(completed, newCursor)
                                }
                                .padding(horizontal = 12.dp),
                    ) {
                        Text(
                            text = word,
                            style = MaterialTheme.typography.bodyMedium,
                            color = BitcoinOrange,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

/** Centers the popup on [center] (window coordinates) while staying clipped to the window. */
private class CenteredPopupPositionProvider(
    private val center: IntOffset,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        // Clamp on both edges: a one-sided clamp clipped chips off-screen on narrow
        // windows and pushed lower rows behind the keyboard in landscape (L5).
        val x =
            (center.x - popupContentSize.width / 2)
                .coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y =
            (center.y - popupContentSize.height / 2)
                .coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
        return IntOffset(x, y)
    }
}

/**
 * Suggestions for the word being edited. [prefix] is the span text before the cursor,
 * [spanText] the whole word span. A word that is already complete at the cursor only
 * suggests longer extensions, so finishing one word of a prefix pair ("art" -> "artist")
 * does not flicker the chips off mid-word (L7) - and with no extensions it stays quiet.
 * Keys/WIF/addresses (uppercase or non-letter prefixes) never raise the overlay.
 */
internal fun bip39Suggestions(
    wordlist: List<String>,
    prefix: String,
    spanText: String,
    limit: Int = MAX_SUGGESTIONS,
): List<String> {
    if (prefix.isEmpty() || !prefix.all { it in 'a'..'z' }) return emptyList()
    if (spanText in wordlist && prefix == spanText) {
        return wordlist.filter { it.startsWith(prefix) && it != prefix }.take(limit)
    }
    return QrFormatParser.suggestBip39Words(wordlist, prefix, limit)
}
