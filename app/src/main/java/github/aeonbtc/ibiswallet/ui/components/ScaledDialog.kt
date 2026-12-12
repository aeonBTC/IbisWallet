package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.aeonbtc.ibiswallet.ui.theme.scaledBy

private const val DIALOG_TYPOGRAPHY_SCALE = 1.08f

/**
 * [Dialog] whose content uses slightly larger type. Detail popups have spare
 * vertical room in their cards, so the text grows without changing padding.
 */
@Composable
fun ScaledDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
    ) {
        ScaledTypography(content = content)
    }
}

@Composable
private fun ScaledTypography(content: @Composable () -> Unit) {
    val baseTypography = MaterialTheme.typography
    val scaledTypography = remember(baseTypography) {
        baseTypography.scaledBy(DIALOG_TYPOGRAPHY_SCALE)
    }
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        typography = scaledTypography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
