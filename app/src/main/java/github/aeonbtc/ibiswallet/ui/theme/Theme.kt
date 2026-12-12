package github.aeonbtc.ibiswallet.ui.theme

import android.app.Activity
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import kotlin.math.min

private fun darkColorSchemeFor(themeColors: IbisThemeColors): ColorScheme =
    darkColorScheme(
        primary = BitcoinOrange,
        onPrimary = themeColors.background,
        primaryContainer = BitcoinOrangeDark,
        onPrimaryContainer = TextPrimary,
        secondary = AccentTeal,
        onSecondary = themeColors.background,
        secondaryContainer = themeColors.surfaceVariant,
        onSecondaryContainer = TextPrimary,
        tertiary = AccentGreen,
        onTertiary = themeColors.background,
        tertiaryContainer = themeColors.surfaceVariant,
        onTertiaryContainer = TextPrimary,
        error = ErrorRed,
        onError = TextPrimary,
        errorContainer = ErrorRed.copy(alpha = 0.2f),
        onErrorContainer = ErrorRed,
        background = themeColors.background,
        onBackground = TextPrimary,
        surface = themeColors.surface,
        onSurface = TextPrimary,
        surfaceVariant = themeColors.surfaceVariant,
        onSurfaceVariant = TextSecondary,
        outline = BorderColor,
        outlineVariant = BorderColor.copy(alpha = 0.5f),
        inverseSurface = TextPrimary,
        inverseOnSurface = themeColors.background,
        inversePrimary = BitcoinOrangeDark,
    )

@Composable
@Suppress("DEPRECATION")
fun IbisWalletTheme(
    themeMode: String = SecureStorage.THEME_MODE_DARK,
    typeface: String = SecureStorage.TYPEFACE_SYSTEM,
    content: @Composable () -> Unit,
) {
    val themeColors =
        if (themeMode == SecureStorage.THEME_MODE_AMOLED) {
            AmoledIbisThemeColors
        } else {
            StandardIbisThemeColors
        }
    val colorScheme = remember(themeColors) { darkColorSchemeFor(themeColors) }
    val density = LocalDensity.current
    val clampedDensity =
        remember(density.density, density.fontScale) {
            Density(
                density = density.density,
                fontScale = min(density.fontScale, 1.15f),
            )
        }
    val typography = remember(typeface) { ibisTypography(typeface) }
    val textStyles = remember(typography, typeface) { ibisTextStyles(typography, typeface) }

    // Press feedback only. Material's ripple also paints hover and focus state layers, which
    // leave a permanent disc behind icon buttons (the top-bar arrows especially) whenever a
    // mouse, stylus or keyboard focus sits on them. Pressed / dragged still light up and then
    // fade out, which is the only feedback the app wants.
    val rippleConfiguration =
        remember {
            RippleConfiguration(
                rippleAlpha =
                    RippleAlpha(
                        pressedAlpha = 0.12f,
                        focusedAlpha = 0f,
                        draggedAlpha = 0.12f,
                        hoveredAlpha = 0f,
                    ),
            )
        }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            // Bar backgrounds are drawn by the app's own top and bottom bars once
            // edge-to-edge is enabled. Only the icon appearance needs setting here.
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }

    CompositionLocalProvider(
        LocalDensity provides clampedDensity,
        LocalIbisThemeColors provides themeColors,
        LocalIbisTextStyles provides textStyles,
        LocalRippleConfiguration provides rippleConfiguration,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}
