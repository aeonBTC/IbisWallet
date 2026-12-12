package github.aeonbtc.ibiswallet.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.automirrored.outlined.CallReceived
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.ui.graphics.vector.ImageVector
import github.aeonbtc.ibiswallet.R

sealed class Screen(val route: String) {
    // Main screens (bottom navigation)
    data object Receive : Screen("receive")

    data object Balance : Screen("balance")

    data object Send : Screen("send")

    // Drawer screens
    data object ManageWallets : Screen("manage_wallets")

    data object ImportWallet : Screen("import_wallet")

    /** Rebuild an existing quorum (any script type) from the Import screen. */
    data object MultisigImportWizard : Screen("multisig_import_wizard")

    /** Generate a new native-SegWit quorum from the Generate wallet screen. */
    data object MultisigGenerateWizard : Screen("multisig_generate_wizard")

    data object ChecksumHelper : Screen("checksum_helper")

    data object GenerateWallet : Screen("generate_wallet")

    data object ElectrumConfig : Screen("electrum_config")

    data object Settings : Screen("settings")

    data object Layer2Options : Screen("layer2_options")

    data object Security : Screen("security")

    data object About : Screen("about")

    data object BackupRestore : Screen("backup_restore")

    // Tools hub
    data object Tools : Screen("tools")

    /** Sign Message tool; an optional wallet id preselects that wallet. */
    data object SignMessage : Screen("sign_message?walletId={walletId}") {
        const val BASE_ROUTE = "sign_message"
        const val WALLET_ID_ARG = "walletId"

        fun createRoute(walletId: String? = null): String =
            if (walletId.isNullOrBlank()) {
                BASE_ROUTE
            } else {
                "$BASE_ROUTE?$WALLET_ID_ARG=$walletId"
            }
    }

    data object VerifyMessage : Screen("verify_message")

    data object Decoder : Screen("decoder")

    // Address and UTXO screens
    data object AllAddresses : Screen("all_addresses")

    data object AllUtxos : Screen("all_utxos")

    // PSBT signing flow (watch-only wallets)
    data object PsbtExport : Screen("psbt_export")

    // Offline PSBT signer (cold-storage - import, review, sign, export - never broadcasts)
    data object SignTransaction : Screen("sign_transaction")

    // PSET signing flow (Liquid watch-only wallets)
    data object LiquidPsetExport : Screen("liquid_pset_export")

    // Sweep private key
    data object SweepPrivateKey : Screen("sweep_private_key")

    // Manual transaction broadcast
    data object BroadcastTransaction : Screen("broadcast_transaction")

    // Layer 2 (Liquid) screens
    data object LiquidServerConfig : Screen("liquid_server_config")

    /**
     * Provider-agnostic Layer 2 center rail (Swap / Transfer / Channels). The open route renders
     * whichever provider is active, so switching providers never navigates or resets the screen.
     */
    data object Layer2Center : Screen("layer2_center")

    data object Swap : Screen("swap")

    data object SparkTransfer : Screen("spark_transfer")

    data object SparkExit : Screen("spark_exit")

    data object ArkTransfer : Screen("ark_transfer")

    data object ArkLifecycle : Screen("ark_lifecycle?tab={tab}") {
        const val BASE_ROUTE = "ark_lifecycle"
        const val TAB_ARG = "tab"

        fun createRoute(tab: String? = null): String =
            if (tab.isNullOrBlank()) {
                BASE_ROUTE
            } else {
                "$BASE_ROUTE?$TAB_ARG=$tab"
            }
    }

    data object LightningNodeConnection : Screen("lightning_node_connection?walletId={walletId}") {
        const val BASE_ROUTE = "lightning_node_connection"
        const val WALLET_ID_ARG = "walletId"

        fun createRoute(walletId: String? = null): String =
            if (walletId.isNullOrBlank()) {
                BASE_ROUTE
            } else {
                "$BASE_ROUTE?$WALLET_ID_ARG=$walletId"
            }
    }

    /** Lightning Node open-channel list (replaces center Swap for LN wallets). */
    data object LightningNodeChannels : Screen("lightning_node_channels")
}

data class BottomNavItem(
    val screen: Screen,
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

// Bottom navigation items in order - Receive (left), Balance (center), Send (right)
val bottomNavItems =
    listOf(
        BottomNavItem(
            screen = Screen.Receive,
            titleRes = R.string.loc_a0ce08ad,
            selectedIcon = Icons.AutoMirrored.Filled.CallReceived,
            unselectedIcon = Icons.AutoMirrored.Outlined.CallReceived,
        ),
        BottomNavItem(
            screen = Screen.Balance,
            titleRes = R.string.loc_63492662,
            selectedIcon = Icons.Filled.AccountBalanceWallet,
            unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        ),
        BottomNavItem(
            screen = Screen.Send,
            titleRes = R.string.loc_074195f3,
            selectedIcon = Icons.AutoMirrored.Filled.CallMade,
            unselectedIcon = Icons.AutoMirrored.Outlined.CallMade,
        ),
    )
