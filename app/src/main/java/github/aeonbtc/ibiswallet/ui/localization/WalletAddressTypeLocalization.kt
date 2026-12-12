package github.aeonbtc.ibiswallet.ui.localization

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.util.ElectrumSeedUtil

@StringRes
fun AddressType.titleRes(): Int =
    when (this) {
        AddressType.LEGACY -> R.string.wallet_address_type_legacy_title
        AddressType.SEGWIT -> R.string.wallet_address_type_segwit_title
        AddressType.NESTED_SEGWIT -> R.string.wallet_address_type_nested_segwit_title
        AddressType.TAPROOT -> R.string.wallet_address_type_taproot_title
    }

@StringRes
fun AddressType.descriptionRes(): Int =
    when (this) {
        AddressType.LEGACY -> R.string.wallet_address_type_legacy_description
        AddressType.SEGWIT -> R.string.wallet_address_type_segwit_description
        AddressType.NESTED_SEGWIT -> R.string.wallet_address_type_nested_segwit_description
        AddressType.TAPROOT -> R.string.wallet_address_type_taproot_description
    }

/**
 * Short label for compact segmented controls. "Nested SegWit" does not fit in a
 * four-way selector that also shows the full description below it.
 */
@StringRes
fun AddressType.compactTitleRes(): Int =
    when (this) {
        AddressType.NESTED_SEGWIT -> R.string.wallet_address_type_nested_segwit_short_title
        else -> titleRes()
    }

fun AddressType.localizedTitle(context: Context): String = context.getString(titleRes())

@Composable
fun AddressType.titleText(): String = stringResource(titleRes())

@Composable
fun AddressType.descriptionText(): String = stringResource(descriptionRes())

@Composable
fun AddressType.compactTitleText(): String = stringResource(compactTitleRes())

/**
 * First line of a script type dropdown row: localized display name plus the untranslatable
 * script token, e.g. "Taproot - P2TR". The line below carries the address hint.
 */
@Composable
fun AddressType.selectorTitleText(): String = "${titleText()} - $scriptName"

@Composable
fun ElectrumSeedUtil.ElectrumSeedType.seedVariantLabel(): String =
    stringResource(
        when (this) {
            ElectrumSeedUtil.ElectrumSeedType.STANDARD -> R.string.wallet_electrum_seed_variant_standard
            ElectrumSeedUtil.ElectrumSeedType.SEGWIT -> R.string.wallet_electrum_seed_variant_segwit
        },
    )
