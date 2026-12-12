package github.aeonbtc.ibiswallet.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage

private val OpenRundeFontFamily =
    FontFamily(
        Font(R.font.open_runde_regular, FontWeight.Normal),
        Font(R.font.open_runde_medium, FontWeight.Medium),
        Font(R.font.open_runde_semibold, FontWeight.SemiBold),
        Font(R.font.open_runde_bold, FontWeight.Bold),
    )

private val AtkinsonHyperlegibleFontFamily =
    FontFamily(
        Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
        Font(R.font.atkinson_hyperlegible_regular, FontWeight.Medium),
        Font(R.font.atkinson_hyperlegible_bold, FontWeight.SemiBold),
        Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold),
    )

private fun fontFamilyFor(typeface: String): FontFamily =
    when (typeface) {
        SecureStorage.TYPEFACE_ATKINSON_HYPERLEGIBLE -> AtkinsonHyperlegibleFontFamily
        SecureStorage.TYPEFACE_OPEN_RUNDE -> OpenRundeFontFamily
        else -> FontFamily.SansSerif
    }

fun ibisTypography(typeface: String) =
    fontFamilyFor(typeface).let { appFontFamily ->
    val sizeScale = if (typeface == SecureStorage.TYPEFACE_ATKINSON_HYPERLEGIBLE) 1.04f else 1f

    Typography(
        displaySmall =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (31 * sizeScale).sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (28 * sizeScale).sp,
                lineHeight = 36.sp,
                letterSpacing = 0.sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (24 * sizeScale).sp,
                lineHeight = 32.sp,
                letterSpacing = 0.sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = (22 * sizeScale).sp,
                lineHeight = 28.sp,
                letterSpacing = 0.sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (16 * sizeScale).sp,
                lineHeight = 24.sp,
                letterSpacing = 0.15.sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (14 * sizeScale).sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (16 * sizeScale).sp,
                lineHeight = 24.sp,
                letterSpacing = 0.5.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (14 * sizeScale).sp,
                lineHeight = 20.sp,
                letterSpacing = 0.25.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = (13 * sizeScale).sp,
                lineHeight = 17.sp,
                letterSpacing = 0.4.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (14 * sizeScale).sp,
                lineHeight = 20.sp,
                letterSpacing = 0.1.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (13 * sizeScale).sp,
                lineHeight = 17.sp,
                letterSpacing = 0.5.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = appFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = (12 * sizeScale).sp,
                lineHeight = 17.sp,
                letterSpacing = 0.5.sp,
            ),
    )
    }

/**
 * Returns a copy with every text size and line height multiplied by [factor].
 * Used by content-dense list screens that have spare vertical room in their cards.
 */
fun Typography.scaledBy(factor: Float): Typography =
    copy(
        displayLarge = displayLarge.scaledBy(factor),
        displayMedium = displayMedium.scaledBy(factor),
        displaySmall = displaySmall.scaledBy(factor),
        headlineLarge = headlineLarge.scaledBy(factor),
        headlineMedium = headlineMedium.scaledBy(factor),
        headlineSmall = headlineSmall.scaledBy(factor),
        titleLarge = titleLarge.scaledBy(factor),
        titleMedium = titleMedium.scaledBy(factor),
        titleSmall = titleSmall.scaledBy(factor),
        bodyLarge = bodyLarge.scaledBy(factor),
        bodyMedium = bodyMedium.scaledBy(factor),
        bodySmall = bodySmall.scaledBy(factor),
        labelLarge = labelLarge.scaledBy(factor),
        labelMedium = labelMedium.scaledBy(factor),
        labelSmall = labelSmall.scaledBy(factor),
    )

private fun TextStyle.scaledBy(factor: Float): TextStyle =
    copy(
        fontSize = fontSize.scaledBy(factor),
        lineHeight = lineHeight.scaledBy(factor),
    )

private fun TextUnit.scaledBy(factor: Float): TextUnit =
    if (isSpecified) this * factor else this

/**
 * Text roles that Material's [Typography] does not expose.
 *
 * These replace the per-call-site font size tweaks that used to be scattered
 * across the UI. Sizes are multiplied by the
 * same typeface scale [ibisTypography] applies, so switching to the Atkinson
 * Hyperlegible accessibility font now scales these rows too.
 */
@Immutable
data class IbisTextStyles(
    /** List row title, 17sp. */
    val rowTitle: TextStyle,
    /** Larger list row title, 18sp. */
    val rowTitleLarge: TextStyle,
    /** Secondary line under a row title, 14sp. */
    val rowSubtitle: TextStyle,
    /** Tertiary row meta such as a timestamp, 15sp. */
    val rowMeta: TextStyle,
    /** Value text in a review row, 17sp at normal weight. */
    val rowValue: TextStyle,
    /** Body copy that needs slightly more weight than bodyMedium, 16sp. */
    val body16: TextStyle,
    /** Small chip and badge label, 12sp. */
    val chipLabel: TextStyle,
)

private fun typefaceSizeScale(typeface: String): Float =
    if (typeface == SecureStorage.TYPEFACE_ATKINSON_HYPERLEGIBLE) 1.04f else 1f

fun ibisTextStyles(
    typography: Typography,
    typeface: String = SecureStorage.TYPEFACE_SYSTEM,
): IbisTextStyles {
    val scale = typefaceSizeScale(typeface)
    return IbisTextStyles(
        rowTitle =
            typography.titleMedium.copy(
                fontSize = (17 * scale).sp,
                lineHeight = (25 * scale).sp,
            ),
        rowTitleLarge =
            typography.titleMedium.copy(
                fontSize = (18 * scale).sp,
                lineHeight = (26 * scale).sp,
            ),
        rowSubtitle =
            typography.bodySmall.copy(
                fontSize = (14 * scale).sp,
                lineHeight = (18 * scale).sp,
            ),
        rowMeta =
            typography.bodySmall.copy(
                fontSize = (15 * scale).sp,
                lineHeight = (19 * scale).sp,
            ),
        rowValue =
            typography.bodyLarge.copy(
                fontSize = (17 * scale).sp,
                lineHeight = (23 * scale).sp,
            ),
        body16 =
            typography.bodyMedium.copy(
                fontSize = (16 * scale).sp,
                lineHeight = (22 * scale).sp,
            ),
        chipLabel =
            typography.labelSmall.copy(
                fontSize = (12 * scale).sp,
                lineHeight = (17 * scale).sp,
            ),
    )
}

val DefaultIbisTextStyles: IbisTextStyles by lazy {
    ibisTextStyles(ibisTypography(SecureStorage.TYPEFACE_SYSTEM))
}

val LocalIbisTextStyles = staticCompositionLocalOf { DefaultIbisTextStyles }

/** Short accessors for the roles in [IbisTextStyles]. */
object IbisText {
    val rowTitle: TextStyle
        @Composable get() = LocalIbisTextStyles.current.rowTitle

    val rowTitleLarge: TextStyle
        @Composable get() = LocalIbisTextStyles.current.rowTitleLarge

    val rowSubtitle: TextStyle
        @Composable get() = LocalIbisTextStyles.current.rowSubtitle

    val rowMeta: TextStyle
        @Composable get() = LocalIbisTextStyles.current.rowMeta

    val rowValue: TextStyle
        @Composable get() = LocalIbisTextStyles.current.rowValue

    val body16: TextStyle
        @Composable get() = LocalIbisTextStyles.current.body16

    val chipLabel: TextStyle
        @Composable get() = LocalIbisTextStyles.current.chipLabel
}
