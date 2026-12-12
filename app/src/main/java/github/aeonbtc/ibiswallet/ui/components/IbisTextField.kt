package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/**
 * Geometry for every text field in the app.
 *
 * Material's own content padding is 16dp above and below the text plus a 56dp minimum height,
 * which renders a single-line field ~60dp tall once the theme's line height is applied. Ibis field
 * text is usually one line, so most of that padding is wasted space. [IbisTextField] passes
 * [ContentPadding] instead and holds a single-line box at [CompactHeight].
 */
object IbisFieldDefaults {
    /** Vertical padding for a compact single-line field. */
    val ContentPadding = PaddingValues(start = 12.dp, top = 6.dp, end = 12.dp, bottom = 6.dp)

    /** Padded variant for multi-line fields and fields with supporting text. */
    val MultilineContentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 8.dp)

    /**
     * Single-line field height. Matches the 40dp that CompactDropdownField renders at, so a field
     * and a dropdown sitting next to each other line up exactly. 6 + line + 6 still fits the theme's
     * line height at the clamped max font scale.
     */
    val CompactHeight = 40.dp

    /** Minimum height for a multi-line field, matching Material's default. */
    val MultilineMinHeight = 56.dp

    /** Material's default minimum width, so a field without an explicit width still fills a form. */
    val MinWidth = 280.dp

    val Shape: Shape = RoundedCornerShape(8.dp)

    /** Gap between a [IbisTextField] title and its box (and under settings control labels). */
    val LabelGap = 2.dp

    /** Inset between a field's border and its leading/trailing icon slot. */
    val IconInset = 8.dp

    @Composable
    fun colors(
        accent: Color = BitcoinOrange,
        error: Color = ErrorRed,
    ): TextFieldColors =
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = BorderColor,
            cursorColor = accent,
            errorBorderColor = error,
        )
}

/**
 * Inset for a control overlaid on a field's bottom-end corner (paste/scan chip, copy tile).
 *
 * A control passed through [IbisTextField]'s leading/trailing slot already carries
 * [IbisFieldDefaults.IconInset]. An overlay is drawn on top of the field instead, so it must supply
 * the same inset itself: flush against the border its opaque background covers the field's 8dp
 * rounded corner and the border line disappears behind it.
 */
fun Modifier.fieldCornerInset(): Modifier =
    padding(end = IbisFieldDefaults.IconInset, bottom = IbisFieldDefaults.IconInset)

/** Caption rendered above a field by [IbisTextField]'s `title`, and by standalone labels. */
@Composable
fun IbisFieldLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = TextSecondary,
        modifier = modifier,
    )
}

/**
 * The app's standard outlined text field.
 *
 * Structurally this is Material's own `OutlinedTextField` - a [BasicTextField] wrapped in
 * [OutlinedTextFieldDefaults.DecorationBox] - built directly so [IbisFieldDefaults.ContentPadding]
 * can be supplied. The `value`/`onValueChange` overloads of `OutlinedTextField` in Material 1.4.0 do
 * not expose `contentPadding`, which is why this exists rather than a thin wrapper around them.
 *
 * Prefer [title] over a floating label: a floating label needs its own notch clearance and keeps the
 * box at Material's 56dp minimum, while [title] sits above the box and lets it stay compact.
 */
@Composable
fun IbisTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = IbisFieldDefaults.Shape,
    colors: TextFieldColors = IbisFieldDefaults.colors(),
) {
    val compact = singleLine
    IbisFieldShell(
        modifier = modifier,
        title = title,
        supportingText = supportingText,
        compact = compact,
    ) { resolvedModifier ->
        IbisStringField(
            value = value,
            onValueChange = onValueChange,
            modifier = resolvedModifier,
            compact = compact,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            prefix = prefix,
            suffix = suffix,
            isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            interactionSource = interactionSource,
            shape = shape,
            colors = colors,
        )
    }
}

/** [TextFieldValue] variant, for fields that manage the cursor/selection themselves. */
@Composable
fun IbisTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    textAlign: TextAlign? = null,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = IbisFieldDefaults.Shape,
    colors: TextFieldColors = IbisFieldDefaults.colors(),
) {
    val compact = singleLine
    IbisFieldShell(
        modifier = modifier,
        title = title,
        supportingText = supportingText,
        compact = compact,
    ) { resolvedModifier ->
        IbisValueField(
            value = value,
            onValueChange = onValueChange,
            modifier = resolvedModifier,
            compact = compact,
            enabled = enabled,
            readOnly = readOnly,
            textStyle = textStyle,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            prefix = prefix,
            suffix = suffix,
                isError = isError,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textAlign = textAlign,
            interactionSource = interactionSource,
            shape = shape,
            colors = colors,
        )
    }
}

private fun Modifier.ibisFieldSizing(
    compact: Boolean,
    fillWidth: Boolean,
): Modifier =
    this
        // Applied before the caller's modifier so a caller's own heightIn/height still wins.
        .widthIn(min = IbisFieldDefaults.MinWidth)
        .heightIn(
            min = if (compact) IbisFieldDefaults.CompactHeight else IbisFieldDefaults.MultilineMinHeight,
        )
        .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)

@Composable
private fun IbisFieldShell(
    modifier: Modifier,
    title: String?,
    supportingText: @Composable (() -> Unit)?,
    compact: Boolean,
    content: @Composable (Modifier) -> Unit,
) {
    if (title == null && supportingText == null) {
        content(Modifier.ibisFieldSizing(compact, fillWidth = false).then(modifier))
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            if (title != null) {
                IbisFieldLabel(title)
                Spacer(modifier = Modifier.height(IbisFieldDefaults.LabelGap))
            }
            content(Modifier.ibisFieldSizing(compact, fillWidth = true))
            if (supportingText != null) {
                // Rendered outside the box: Material counts supporting text inside the field's
                // height budget, which silently shrank a single-line box by ~4dp.
                Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = IbisFieldDefaults.ContentPadding.calculateStartPadding(LocalLayoutDirection.current),
                                end = IbisFieldDefaults.ContentPadding.calculateEndPadding(LocalLayoutDirection.current),
                            ),
                ) {
                    // Material renders supporting text at bodySmall; keep that size now that it
                    // lives outside the field's own decoration.
                    ProvideTextStyle(MaterialTheme.typography.bodySmall) { supportingText() }
                }
            }
        }
    }
}

@Composable
private fun IbisStringField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    compact: Boolean,
    enabled: Boolean,
    readOnly: Boolean,
    textStyle: TextStyle,
    placeholder: @Composable (() -> Unit)?,
    leadingIcon: @Composable (() -> Unit)?,
    trailingIcon: @Composable (() -> Unit)?,
    prefix: @Composable (() -> Unit)?,
    suffix: @Composable (() -> Unit)?,
    isError: Boolean,
    visualTransformation: VisualTransformation,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    singleLine: Boolean,
    minLines: Int,
    maxLines: Int,
    interactionSource: MutableInteractionSource?,
    shape: Shape,
    colors: TextFieldColors,
) {
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val errorMessage = stringResource(R.string.loc_9c1c9375)
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier =
                modifier.semantics {
                    if (isError) error(errorMessage)
                },
            enabled = enabled,
            readOnly = readOnly,
            textStyle = resolvedTextStyle(textStyle, enabled, isError, resolvedInteractionSource, colors),
            cursorBrush = SolidColor(colors.cursorColor),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = resolvedInteractionSource,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            decorationBox = { innerTextField ->
                IbisFieldDecoration(
                    value = value,
                    innerTextField = innerTextField,
                    enabled = enabled,
                    singleLine = singleLine,
                    visualTransformation = visualTransformation,
                    interactionSource = resolvedInteractionSource,
                    isError = isError,
                    placeholder = placeholder,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    compact = compact,
                    shape = shape,
                    colors = colors,
                )
            },
        )
    }
}

@Composable
private fun IbisValueField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier,
    compact: Boolean,
    enabled: Boolean,
    readOnly: Boolean,
    textStyle: TextStyle,
    placeholder: @Composable (() -> Unit)?,
    leadingIcon: @Composable (() -> Unit)?,
    trailingIcon: @Composable (() -> Unit)?,
    prefix: @Composable (() -> Unit)?,
    suffix: @Composable (() -> Unit)?,
    isError: Boolean,
    visualTransformation: VisualTransformation,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    singleLine: Boolean,
    minLines: Int,
    maxLines: Int,
    textAlign: TextAlign?,
    interactionSource: MutableInteractionSource?,
    shape: Shape,
    colors: TextFieldColors,
) {
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val errorMessage = stringResource(R.string.loc_9c1c9375)
    val resolvedTextStyle =
        resolvedTextStyle(textStyle, enabled, isError, resolvedInteractionSource, colors)
            .let { if (textAlign != null) it.copy(textAlign = textAlign) else it }
    CompositionLocalProvider(LocalTextSelectionColors provides colors.textSelectionColors) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier =
                modifier.semantics {
                    if (isError) error(errorMessage)
                },
            enabled = enabled,
            readOnly = readOnly,
            textStyle = resolvedTextStyle,
            cursorBrush = SolidColor(colors.cursorColor),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = resolvedInteractionSource,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            decorationBox = { innerTextField ->
                IbisFieldDecoration(
                    value = value.text,
                    innerTextField = innerTextField,
                    enabled = enabled,
                    singleLine = singleLine,
                    visualTransformation = visualTransformation,
                    interactionSource = resolvedInteractionSource,
                    isError = isError,
                    placeholder = placeholder,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon,
                    prefix = prefix,
                    suffix = suffix,
                    compact = compact,
                    shape = shape,
                    colors = colors,
                )
            },
        )
    }
}

/** Text colour follows Material's own rules: the style's colour wins when explicitly set. */
@Composable
private fun resolvedTextStyle(
    textStyle: TextStyle,
    enabled: Boolean,
    isError: Boolean,
    interactionSource: MutableInteractionSource,
    colors: TextFieldColors,
): TextStyle {
    val focused = interactionSource.collectIsFocusedAsState().value
    val textColor: Color =
        when {
            textStyle.color.isSpecified -> textStyle.color
            focused -> colors.focusedTextColor
            else -> colors.unfocusedTextColor
        }
    return textStyle.merge(TextStyle(color = textColor))
}

@Composable
private fun IbisFieldDecoration(
    value: String,
    innerTextField: @Composable () -> Unit,
    enabled: Boolean,
    singleLine: Boolean,
    visualTransformation: VisualTransformation,
    interactionSource: MutableInteractionSource,
    isError: Boolean,
    placeholder: @Composable (() -> Unit)?,
    leadingIcon: @Composable (() -> Unit)?,
    trailingIcon: @Composable (() -> Unit)?,
    prefix: @Composable (() -> Unit)?,
    suffix: @Composable (() -> Unit)?,
    compact: Boolean,
    shape: Shape,
    colors: TextFieldColors,
) {
    // Material reserves a 48dp interactable box for each icon slot, which forced any field with a
    // leading/trailing icon to stay 48dp tall no matter what the content needed. The app's in-field
    // icons are deliberately compact (22dp scan/paste pair), so let the slot size to the icon.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
    OutlinedTextFieldDefaults.DecorationBox(
        value = value,
        innerTextField = innerTextField,
        enabled = enabled,
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        interactionSource = interactionSource,
        isError = isError,
        // One hint size everywhere: 16sp body, whatever the call site's input style is.
        placeholder =
            placeholder?.let { content ->
                {
                    ProvideTextStyle(MaterialTheme.typography.bodyLarge) { content() }
                }
            },
        // Material places the icon slots flush against the border; inset them so the glyphs do not
        // touch the outline (the trailing eye/paste pair looked cramped at 2-4dp from the edge).
        leadingIcon =
            leadingIcon?.let { content ->
                {
                    Box(modifier = Modifier.padding(start = IbisFieldDefaults.IconInset)) { content() }
                }
            },
        trailingIcon =
            trailingIcon?.let { content ->
                {
                    Box(modifier = Modifier.padding(end = IbisFieldDefaults.IconInset)) { content() }
                }
            },
        prefix = prefix,
        suffix = suffix,
        colors = colors,
        contentPadding =
            if (compact) IbisFieldDefaults.ContentPadding else IbisFieldDefaults.MultilineContentPadding,
        container = {
            OutlinedTextFieldDefaults.Container(
                enabled = enabled,
                isError = isError,
                interactionSource = interactionSource,
                colors = colors,
                shape = shape,
            )
        },
    )
    }
}
