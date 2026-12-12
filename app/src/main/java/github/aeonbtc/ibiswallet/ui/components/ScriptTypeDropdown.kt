package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface

/**
 * One row of a [ScriptTypeDropdown].
 *
 * [title] is the first line (display name plus the untranslatable script token, e.g.
 * "Taproot - P2TR"); [subtitle] is the address hint on the second line, so one option shows
 * everything the old segmented buttons split across two labels and a line below the grid.
 */
data class ScriptTypeOption<T>(
    val value: T,
    val title: String,
    val subtitle: String,
    val enabled: Boolean = true,
)

/**
 * Script/address type selector rendered as a dropdown.
 *
 * Replaces the button grids that used to be repeated on Import, Generate, Duress setup and the
 * multisig import wizard. The collapsed field mirrors the selected row (title + subtitle) and each
 * menu row shows both lines, so provider-neutral copy stays identical in every screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ScriptTypeDropdown(
    options: List<ScriptTypeOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.value == selected } ?: options.firstOrNull() ?: return

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        CompactDropdownField(
            value = current.title,
            subtitle = current.subtitle,
            expanded = expanded,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier =
                Modifier
                    .exposedDropdownSize(true)
                    .background(DarkSurface),
        ) {
            options.forEach { option ->
                val isSelected = option.value == selected
                // Material's DropdownMenuItem pins every row to 48dp (sizeIn min == max), which
                // clips a subtitle that wraps on a narrow menu. A plain row grows to fit both
                // lines and keeps the option text aligned by always reserving the check slot.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = option.enabled) {
                                onSelect(option.value)
                                expanded = false
                            }
                            .alpha(if (option.enabled) 1f else 0.4f)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    DropdownOptionText(
                        title = option.title,
                        subtitle = option.subtitle,
                        selected = isSelected && option.enabled,
                    )
                }
            }
        }
    }
}
