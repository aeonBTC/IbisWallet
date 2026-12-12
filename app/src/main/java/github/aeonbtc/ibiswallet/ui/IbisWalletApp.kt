
package github.aeonbtc.ibiswallet.ui

import android.Manifest
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.ArkEvent
import github.aeonbtc.ibiswallet.data.model.ArkReceiveKind
import github.aeonbtc.ibiswallet.data.model.ArkTransferState
import github.aeonbtc.ibiswallet.data.model.ArkWalletState
import github.aeonbtc.ibiswallet.data.model.FeeEstimationResult
import github.aeonbtc.ibiswallet.data.model.Layer2Provider
import github.aeonbtc.ibiswallet.data.model.LightningNodeEvent
import github.aeonbtc.ibiswallet.data.model.LiquidTxSource
import github.aeonbtc.ibiswallet.data.model.LiquidWalletState
import github.aeonbtc.ibiswallet.data.model.SparkClaimOutcome
import github.aeonbtc.ibiswallet.data.model.SparkEvent
import github.aeonbtc.ibiswallet.data.model.SparkExitAlreadyCompleteException
import github.aeonbtc.ibiswallet.data.model.SparkExitFlowState
import github.aeonbtc.ibiswallet.data.model.SparkExitFundingUtxo
import github.aeonbtc.ibiswallet.data.model.SparkExitLeafScope
import github.aeonbtc.ibiswallet.data.model.SparkExitLiveUtxo
import github.aeonbtc.ibiswallet.data.model.SparkReceiveKind
import github.aeonbtc.ibiswallet.data.model.SparkSendState
import github.aeonbtc.ibiswallet.data.model.SparkToken
import github.aeonbtc.ibiswallet.data.model.SparkWalletState
import github.aeonbtc.ibiswallet.data.model.SyncProgress
import github.aeonbtc.ibiswallet.data.model.UtxoInfo
import github.aeonbtc.ibiswallet.data.model.WalletLayer
import github.aeonbtc.ibiswallet.data.model.WalletPolicyType
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinRole
import github.aeonbtc.ibiswallet.data.repository.SingleTxBoardOutcome
import github.aeonbtc.ibiswallet.data.repository.planSingleTxBoard
import github.aeonbtc.ibiswallet.navigation.Screen
import github.aeonbtc.ibiswallet.navigation.bottomNavItems
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.ui.components.AppLaunchLoadingScreen
import github.aeonbtc.ibiswallet.ui.components.CertificateDialog
import github.aeonbtc.ibiswallet.ui.components.DrawerContent
import github.aeonbtc.ibiswallet.ui.components.DrawerItem
import github.aeonbtc.ibiswallet.ui.components.HeaderSettingsCog
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisConfirmDialog
import github.aeonbtc.ibiswallet.ui.components.IbisInfoDialog
import github.aeonbtc.ibiswallet.ui.components.LayerSwitcher
import github.aeonbtc.ibiswallet.ui.components.LayerSwitcherCenterMode
import github.aeonbtc.ibiswallet.ui.components.LightningNodeConnectionStatusCard
import github.aeonbtc.ibiswallet.ui.components.PayjoinSendSuccessDialog
import github.aeonbtc.ibiswallet.ui.components.SparkConnectionCard
import github.aeonbtc.ibiswallet.ui.components.StatusDot
import github.aeonbtc.ibiswallet.ui.components.WalletSelectorDropdown
import github.aeonbtc.ibiswallet.ui.components.WalletSelectorPanel
import github.aeonbtc.ibiswallet.ui.screens.AboutScreen
import github.aeonbtc.ibiswallet.ui.screens.AllAddressesScreen
import github.aeonbtc.ibiswallet.ui.screens.AllUtxosScreen
import github.aeonbtc.ibiswallet.ui.screens.ArkBalanceScreen
import github.aeonbtc.ibiswallet.ui.screens.ArkLifecycleScreen
import github.aeonbtc.ibiswallet.ui.screens.ArkManageTab
import github.aeonbtc.ibiswallet.ui.screens.ArkReceiveScreen
import github.aeonbtc.ibiswallet.ui.screens.ArkSendScreen
import github.aeonbtc.ibiswallet.ui.screens.ArkTransferScreen
import github.aeonbtc.ibiswallet.ui.screens.BackupRestoreScreen
import github.aeonbtc.ibiswallet.ui.screens.BackupWalletEntry
import github.aeonbtc.ibiswallet.ui.screens.BalanceScreen
import github.aeonbtc.ibiswallet.ui.screens.BroadcastTransactionScreen
import github.aeonbtc.ibiswallet.ui.screens.ChecksumHelperScreen
import github.aeonbtc.ibiswallet.ui.screens.CombinedServerConfigScreen
import github.aeonbtc.ibiswallet.ui.screens.CurrentServerCard
import github.aeonbtc.ibiswallet.ui.screens.DONATE_BITCOIN_URI
import github.aeonbtc.ibiswallet.ui.screens.DecoderScreen
import github.aeonbtc.ibiswallet.ui.screens.ElectrumConfigScreen
import github.aeonbtc.ibiswallet.ui.screens.FullBackupPreview
import github.aeonbtc.ibiswallet.ui.screens.GenerateWalletScreen
import github.aeonbtc.ibiswallet.ui.screens.ImportWalletScreen
import github.aeonbtc.ibiswallet.ui.screens.KeyMaterialInfo
import github.aeonbtc.ibiswallet.ui.screens.Layer2OptionsScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeBalanceScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeChannelsScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeConnectionScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeOnchainBalanceScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeOnchainReceiveScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeOnchainSendScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeReceiveScreen
import github.aeonbtc.ibiswallet.ui.screens.LightningNodeSendScreen
import github.aeonbtc.ibiswallet.ui.screens.LiquidBalanceScreen
import github.aeonbtc.ibiswallet.ui.screens.LiquidCurrentServerCard
import github.aeonbtc.ibiswallet.ui.screens.LiquidPsetScreen
import github.aeonbtc.ibiswallet.ui.screens.LiquidReceiveScreen
import github.aeonbtc.ibiswallet.ui.screens.LiquidSendScreen
import github.aeonbtc.ibiswallet.ui.screens.LiquidServerConfigScreen
import github.aeonbtc.ibiswallet.ui.screens.LockScreen
import github.aeonbtc.ibiswallet.ui.screens.ManageWalletsScreen
import github.aeonbtc.ibiswallet.ui.screens.MultisigSignerWallet
import github.aeonbtc.ibiswallet.ui.screens.MultisigWizardMode
import github.aeonbtc.ibiswallet.ui.screens.MultisigWizardScreen
import github.aeonbtc.ibiswallet.ui.screens.PsbtScreen
import github.aeonbtc.ibiswallet.ui.screens.ReceiveScreen
import github.aeonbtc.ibiswallet.ui.screens.SecurityScreen
import github.aeonbtc.ibiswallet.ui.screens.SendScreen
import github.aeonbtc.ibiswallet.ui.screens.ServerConfigSection
import github.aeonbtc.ibiswallet.ui.screens.SettingsScreen
import github.aeonbtc.ibiswallet.ui.screens.SignMessageScreen
import github.aeonbtc.ibiswallet.ui.screens.SignTransactionScreen
import github.aeonbtc.ibiswallet.ui.screens.SparkBalanceScreen
import github.aeonbtc.ibiswallet.ui.screens.SparkExitScreen
import github.aeonbtc.ibiswallet.ui.screens.SparkReceiveScreen
import github.aeonbtc.ibiswallet.ui.screens.SparkSendScreen
import github.aeonbtc.ibiswallet.ui.screens.SparkTransferScreen
import github.aeonbtc.ibiswallet.ui.screens.SwapScreen
import github.aeonbtc.ibiswallet.ui.screens.SweepPrivateKeyScreen
import github.aeonbtc.ibiswallet.ui.screens.ToolsScreen
import github.aeonbtc.ibiswallet.ui.screens.VerifyMessageScreen
import github.aeonbtc.ibiswallet.ui.screens.WalletInfo
import github.aeonbtc.ibiswallet.ui.screens.WelcomeDialog
import github.aeonbtc.ibiswallet.ui.screens.formatAmount
import github.aeonbtc.ibiswallet.ui.theme.ArkRust
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.LiquidTeal
import github.aeonbtc.ibiswallet.ui.theme.SparkPurple
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TorPurple
import github.aeonbtc.ibiswallet.util.AppUpdateInstaller
import github.aeonbtc.ibiswallet.util.Bip329LabelCounts
import github.aeonbtc.ibiswallet.util.Bip329LabelScope
import github.aeonbtc.ibiswallet.util.InputLimits
import github.aeonbtc.ibiswallet.util.ParsedSendRecipient
import github.aeonbtc.ibiswallet.util.ReleaseNotesFormatter
import github.aeonbtc.ibiswallet.util.ServerConnectError
import github.aeonbtc.ibiswallet.util.SparkServiceErrors
import github.aeonbtc.ibiswallet.util.WalletNotificationHelper
import github.aeonbtc.ibiswallet.util.WalletNotificationPolicy
import github.aeonbtc.ibiswallet.util.getNfcAvailability
import github.aeonbtc.ibiswallet.util.layer2RecipientValidationError
import github.aeonbtc.ibiswallet.util.parseSendRecipient
import github.aeonbtc.ibiswallet.util.readBytesWithLimit
import github.aeonbtc.ibiswallet.util.resolveLayer2SendDraft
import github.aeonbtc.ibiswallet.util.resolveSendRoute
import github.aeonbtc.ibiswallet.viewmodel.AppUpdateDownloadState
import github.aeonbtc.ibiswallet.viewmodel.ArkDbTransferProgress
import github.aeonbtc.ibiswallet.viewmodel.ArkViewModel
import github.aeonbtc.ibiswallet.viewmodel.LightningNodeViewModel
import github.aeonbtc.ibiswallet.viewmodel.LiquidEvent
import github.aeonbtc.ibiswallet.viewmodel.LiquidViewModel
import github.aeonbtc.ibiswallet.viewmodel.SendScreenDraft
import github.aeonbtc.ibiswallet.viewmodel.SparkViewModel
import github.aeonbtc.ibiswallet.viewmodel.WalletEvent
import github.aeonbtc.ibiswallet.viewmodel.WalletViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

private enum class WalletAuthPurpose {
    OPEN_WALLET,
    DISABLE_LOCK,
}

private const val LOCKED_WALLET_AUTH_TTL_MS = 5 * 60 * 1000L

private data class PendingWalletUnlock(
    val walletId: String,
    val walletName: String,
    val isLocked: Boolean,
    val purpose: WalletAuthPurpose,
    val targetLayer: WalletLayer,
    val navigateToBalance: Boolean,
    val securityMethod: SecureStorage.SecurityMethod,
    val id: Long = System.nanoTime(),
)

private data class PendingSensitiveAuth(
    val action: () -> Unit,
    val securityMethod: SecureStorage.SecurityMethod,
    val purpose: SensitiveAuthPurpose = SensitiveAuthPurpose.KEY_MATERIAL,
    val id: Long = System.nanoTime(),
)

private enum class SensitiveAuthPurpose {
    KEY_MATERIAL,
    SPEND,
    DISABLE_PIN,
}

private sealed class SwipeAction {
    data class NavigateTab(val route: String) : SwipeAction()
    data class SwitchWallet(val walletId: String) : SwipeAction()
    data class SwitchLayer(val layer: WalletLayer, val exitTransferRoute: String? = null) : SwipeAction()
}

private data class PendingSwipe(
    val action: SwipeAction,
    val id: Long = System.nanoTime(),
)

/**
 * Resolves the active Layer 2 provider for a wallet. Priority is Ark > Lightning >
 * Spark > Liquid, but a provider only wins when it is actually usable: the global
 * Layer 2 toggle must be on and the wallet must meet the provider's eligibility
 * (seed format, watch-only, Ark eligibility). Previously the derivation read only the
 * per-wallet enabled maps, so a stale/multi-true map could mask a usable provider
 * below it (F7).
 */
internal fun resolveActiveLayer2Provider(
    walletId: String?,
    arkEnabled: Boolean,
    arkGlobalEnabled: Boolean,
    arkEligible: Boolean,
    lightningEnabled: Boolean,
    lightningGlobalEnabled: Boolean,
    sparkEnabled: Boolean,
    sparkGlobalEnabled: Boolean,
    liquidEnabled: Boolean,
    liquidGlobalEnabled: Boolean,
    liquidWatchOnly: Boolean,
    isWatchOnly: Boolean,
    isBip39Seed: Boolean,
): Layer2Provider {
    if (walletId == null) return Layer2Provider.NONE
    return when {
        arkGlobalEnabled && arkEnabled && arkEligible && !isWatchOnly && isBip39Seed ->
            Layer2Provider.ARK
        lightningGlobalEnabled && lightningEnabled -> Layer2Provider.LIGHTNING
        sparkGlobalEnabled && sparkEnabled && !isWatchOnly && isBip39Seed -> Layer2Provider.SPARK
        liquidGlobalEnabled && (liquidWatchOnly || liquidEnabled) &&
            (!isWatchOnly || liquidWatchOnly) -> Layer2Provider.LIQUID
        else -> Layer2Provider.NONE
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IbisWalletApp(
    viewModel: WalletViewModel = viewModel(),
    liquidViewModel: LiquidViewModel = viewModel(),
    sparkViewModel: SparkViewModel = viewModel(),
    arkViewModel: ArkViewModel = viewModel(),
    lightningNodeViewModel: LightningNodeViewModel = viewModel(),
    onLockApp: () -> Unit = {},
    onAutoWipe: () -> Unit = {},
    appUnlockCounter: Int = 0,
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val secureStorage = remember(context) { SecureStorage.getInstance(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val walletSettingsRefreshVersion by viewModel.settingsRefreshVersion.collectAsStateWithLifecycle()
    val liquidSettingsRefreshVersion by liquidViewModel.settingsRefreshVersion.collectAsStateWithLifecycle()
    var walletNotificationsEnabled by remember(walletSettingsRefreshVersion) {
        mutableStateOf(viewModel.isWalletNotificationsEnabled())
    }
    var foregroundConnectivityEnabled by remember(walletSettingsRefreshVersion) {
        mutableStateOf(viewModel.isForegroundConnectivityEnabled())
    }
    var appUpdateCheckEnabled by remember(walletSettingsRefreshVersion) {
        mutableStateOf(viewModel.isAppUpdateCheckEnabled())
    }
    val notificationPermissionGranted = WalletNotificationHelper.hasNotificationPermission(context)
    val systemNotificationsEnabled = WalletNotificationHelper.areNotificationsEnabledInSystem(context)
    val walletNotificationDeliveryState =
        WalletNotificationPolicy.resolveDeliveryState(
            appEnabled = walletNotificationsEnabled,
            permissionGranted = notificationPermissionGranted,
            systemNotificationsEnabled = systemNotificationsEnabled,
        )
    val electrumStatusTorBootstrapping = stringResource(R.string.loc_268af6fe)
    val electrumStatusConnecting = stringResource(R.string.loc_066df953)
    val electrumStatusConnected = stringResource(R.string.loc_98469a16)
    val electrumStatusDisconnected = stringResource(R.string.loc_82e9d0dd)
    val bip329ExportEmptyMessage = stringResource(R.string.loc_ba113750)
    val bip329ExportSuccessMessage = stringResource(R.string.loc_c5473c1d)
    val bip329ExportErrorMessage = stringResource(R.string.loc_45e5d14f)
    val bip329ImportEmptyMessage = stringResource(R.string.loc_9efb1540)
    val bip329ImportSuccessMessage = stringResource(R.string.loc_a70e9a3b)
    val bip329ImportErrorMessage = stringResource(R.string.loc_4be4f258)
    val duressSetupErrorMessage = stringResource(R.string.loc_e95ede4f)

    val walletNotificationsAndroidBlocked = stringResource(R.string.wallet_notifications_android_blocked)
    val walletNotificationsPermissionDenied = stringResource(R.string.wallet_notifications_permission_denied)
    val initialSyncComplete by viewModel.initialSyncComplete.collectAsStateWithLifecycle()
    val initialLiquidSyncComplete by liquidViewModel.initialLiquidSyncComplete.collectAsStateWithLifecycle()

    val walletState by viewModel.walletState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sendSigningState by viewModel.sendSigningState.collectAsStateWithLifecycle()
    val payjoinState by viewModel.payjoinState.collectAsStateWithLifecycle()
    val serversState by viewModel.serversState.collectAsStateWithLifecycle()
    val mempoolUrl by viewModel.mempoolUrlState.collectAsStateWithLifecycle()
    val mempoolServer by viewModel.mempoolServerState.collectAsStateWithLifecycle()
    val torState by viewModel.torState.collectAsStateWithLifecycle()
    val layer1Denomination by viewModel.denominationState.collectAsStateWithLifecycle()
    val appLocale by viewModel.appLocale.collectAsStateWithLifecycle()
    val feeEstimationState by viewModel.feeEstimationState.collectAsStateWithLifecycle()
    val minFeeRate by viewModel.minFeeRate.collectAsStateWithLifecycle()
    val btcPrice by viewModel.btcPriceState.collectAsStateWithLifecycle()
    val appUpdateStatus by viewModel.appUpdateStatus.collectAsStateWithLifecycle()
    val appUpdatePrompt by viewModel.appUpdatePrompt.collectAsStateWithLifecycle()
    val appUpdateDownload by viewModel.appUpdateDownload.collectAsStateWithLifecycle()
    val priceCurrency by viewModel.priceCurrencyState.collectAsStateWithLifecycle()
    val historicalTxFiatEnabled by viewModel.historicalTxFiatEnabledState.collectAsStateWithLifecycle()
    val historicalTxBtcPrices by viewModel.historicalTxBtcPriceState.collectAsStateWithLifecycle()
    var showHistoricalTxPrices by remember { mutableStateOf(false) }
    val autoSwitchServer by viewModel.autoSwitchServer.collectAsStateWithLifecycle()
    val syncingWalletId by viewModel.syncingWalletId.collectAsStateWithLifecycle()
    val privacyMode by viewModel.privacyMode.collectAsStateWithLifecycle()
    var showPrivacyModeHintDialog by remember { mutableStateOf(false) }
    val swipeMode by viewModel.swipeMode.collectAsStateWithLifecycle()
    val balanceDateFormat by viewModel.balanceDateFormatState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeModeState.collectAsStateWithLifecycle()
    val typeface by viewModel.typefaceState.collectAsStateWithLifecycle()
    val certDialogState by viewModel.certDialogState.collectAsStateWithLifecycle()
    val liquidCertDialogState by liquidViewModel.certDialogState.collectAsStateWithLifecycle()
    val isDuressMode by viewModel.isDuressMode.collectAsStateWithLifecycle()
    val pendingSendInput by viewModel.pendingSendInput.collectAsStateWithLifecycle()
    val walletLastFullSyncTimes by viewModel.walletLastFullSyncTimes.collectAsStateWithLifecycle()

    // Layer 2 (Liquid) state
    val isLayer2Enabled by liquidViewModel.isLayer2Enabled.collectAsStateWithLifecycle()
    val activeLayer by liquidViewModel.activeLayer.collectAsStateWithLifecycle()
    val liquidState by liquidViewModel.liquidState.collectAsStateWithLifecycle()
    val loadedLiquidWalletId by liquidViewModel.loadedWalletId.collectAsStateWithLifecycle()
    val liquidServersState by liquidViewModel.liquidServersState.collectAsStateWithLifecycle()
    val liquidEnabledWallets by liquidViewModel.liquidEnabledWallets.collectAsStateWithLifecycle()
    val liquidGapLimits by liquidViewModel.liquidGapLimits.collectAsStateWithLifecycle()
    val sparkEnabledWallets by sparkViewModel.sparkEnabledWallets.collectAsStateWithLifecycle()
    val sparkState by sparkViewModel.sparkState.collectAsStateWithLifecycle()
    val sparkSendState by sparkViewModel.sendState.collectAsStateWithLifecycle()
    val sparkReceiveState by sparkViewModel.receiveState.collectAsStateWithLifecycle()
    val sparkPendingLnInvoice by sparkViewModel.pendingLnInvoice.collectAsStateWithLifecycle()
    val sparkAddressLabels by sparkViewModel.sparkAddressLabels.collectAsStateWithLifecycle()
    val loadedSparkWalletId by sparkViewModel.loadedWalletId.collectAsStateWithLifecycle()
    val isSparkConnected by sparkViewModel.isSparkConnected.collectAsStateWithLifecycle()
    val isSparkConnecting by sparkViewModel.isSparkConnecting.collectAsStateWithLifecycle()
    val isSparkLayer2Enabled by sparkViewModel.isSparkLayer2Enabled.collectAsStateWithLifecycle()
    val arkEnabledWallets by arkViewModel.arkEnabledWallets.collectAsStateWithLifecycle()
    val arkState by arkViewModel.arkState.collectAsStateWithLifecycle()
    val arkSendState by arkViewModel.sendState.collectAsStateWithLifecycle()
    val arkReceiveState by arkViewModel.receiveState.collectAsStateWithLifecycle()
    val arkTransferState by arkViewModel.transferState.collectAsStateWithLifecycle()
    val arkLifecycleState by arkViewModel.lifecycleState.collectAsStateWithLifecycle()
    val arkMailboxRescanBlocked by arkViewModel.mailboxRescanBlocked.collectAsStateWithLifecycle()
    val arkLastMailboxRescan by arkViewModel.lastMailboxRescan.collectAsStateWithLifecycle()
    val arkAddressLabels by arkViewModel.arkAddressLabels.collectAsStateWithLifecycle()
    val arkMovementLabels by arkViewModel.arkMovementLabels.collectAsStateWithLifecycle()
    val loadedArkWalletId by arkViewModel.loadedWalletId.collectAsStateWithLifecycle()
    val isArkConnected by arkViewModel.isArkConnected.collectAsStateWithLifecycle()
    val isArkConnecting by arkViewModel.isArkConnecting.collectAsStateWithLifecycle()
    val isArkLayer2Enabled by arkViewModel.isArkLayer2Enabled.collectAsStateWithLifecycle()
    val isRecoveringArkOnchain by arkViewModel.isRecoveringOnchain.collectAsStateWithLifecycle()
    val arkAutoDelegatedRefreshEnabled by
        arkViewModel.autoDelegatedRefreshEnabled.collectAsStateWithLifecycle()
    val arkAutoBoardEnabled by arkViewModel.autoBoardEnabled.collectAsStateWithLifecycle()
    val arkAutoDbBackupEnabled by
        arkViewModel.autoDbBackupEnabled.collectAsStateWithLifecycle()
    val arkAutoDbBackupFolderUri by
        arkViewModel.autoDbBackupFolderUri.collectAsStateWithLifecycle()
    val arkAutoDbBackupLastMs by
        arkViewModel.autoDbBackupLastMs.collectAsStateWithLifecycle()
    val arkLatestAutoDbBackup by
        arkViewModel.latestAutoDbBackup.collectAsStateWithLifecycle()
    val arkAutoDbBackupLoading by
        arkViewModel.autoDbBackupLoading.collectAsStateWithLifecycle()
    val arkDbTransferInProgress by
        arkViewModel.dbTransferInProgress.collectAsStateWithLifecycle()
    val arkEmergencyExitFeeQuote by
        arkViewModel.emergencyExitFeeQuote.collectAsStateWithLifecycle()
    val arkRemainingExitTransactions by
        arkViewModel.remainingExitTransactions.collectAsStateWithLifecycle()
    val arkPresignedExitPlan by arkViewModel.presignedExitPlan.collectAsStateWithLifecycle()
    val arkDbBackupProtectionRevision by
        arkViewModel.dbBackupProtectionRevision.collectAsStateWithLifecycle()
    val arkBackupAlertDismissedWalletIds by
        arkViewModel.backupAlertDismissedWalletIds.collectAsStateWithLifecycle()
    val arkRefreshAlertSnoozeUntilMs by
        arkViewModel.refreshAlertSnoozeUntilMs.collectAsStateWithLifecycle()
    val arkEsploraAddress by arkViewModel.arkEsploraAddress.collectAsStateWithLifecycle()
    val lightningEnabledWallets by lightningNodeViewModel.lightningEnabledWallets.collectAsStateWithLifecycle()
    val lightningNodeState by lightningNodeViewModel.walletState.collectAsStateWithLifecycle()
    val lightningSendState by lightningNodeViewModel.sendState.collectAsStateWithLifecycle()
    val lightningReceiveState by lightningNodeViewModel.receiveState.collectAsStateWithLifecycle()
    val lightningOnchainState by lightningNodeViewModel.onchainState.collectAsStateWithLifecycle()
    val loadedLightningWalletId by lightningNodeViewModel.loadedWalletId.collectAsStateWithLifecycle()
    val isLightningConnected by lightningNodeViewModel.isConnected.collectAsStateWithLifecycle()
    val isLightningConnecting by lightningNodeViewModel.isConnecting.collectAsStateWithLifecycle()
    val isLightningNodeLayer2Enabled by lightningNodeViewModel.isLightningNodeLayer2Enabled.collectAsStateWithLifecycle()
    val lightningConnectionTestResult by lightningNodeViewModel.connectionTestResult.collectAsStateWithLifecycle()
    val isLightningTestingConnection by lightningNodeViewModel.isTestingConnection.collectAsStateWithLifecycle()
    val lightningConnectionTestPhase by lightningNodeViewModel.connectionTestPhase.collectAsStateWithLifecycle()
    val lightningNodeLightningAddress by lightningNodeViewModel.lightningAddress.collectAsStateWithLifecycle()
    val lightningChannels by lightningNodeViewModel.channels.collectAsStateWithLifecycle()
    val lightningChannelsLoading by lightningNodeViewModel.channelsLoading.collectAsStateWithLifecycle()
    val lightningChannelsError by lightningNodeViewModel.channelsError.collectAsStateWithLifecycle()
    val lightningConfigRevision by lightningNodeViewModel.configRevision.collectAsStateWithLifecycle()
    val lightningOnchainMinFeeRate by lightningNodeViewModel.onchainMinFeeRate.collectAsStateWithLifecycle()
    // LN L1 fee floor - prefer node's chain-backend minrelay (via LND/CLN) over Electrum default.
    val lightningMinFeeRate = lightningOnchainMinFeeRate ?: minFeeRate
    val layer2Denomination by liquidViewModel.denominationState.collectAsStateWithLifecycle()
    val liquidExplorer by liquidViewModel.liquidExplorer.collectAsStateWithLifecycle()
    val arkExplorer by arkViewModel.arkExplorer.collectAsStateWithLifecycle()
    val arkExplorerUrl by arkViewModel.arkExplorerUrl.collectAsStateWithLifecycle()
    val isLiquidConnected by liquidViewModel.isLiquidConnected.collectAsStateWithLifecycle()
    val isLiquidConnecting by liquidViewModel.isLiquidConnecting.collectAsStateWithLifecycle()
    val liquidBannerDismissed by liquidViewModel.liquidBannerDismissed.collectAsStateWithLifecycle()
    val isLiquidTorEnabled by liquidViewModel.isLiquidTorEnabled.collectAsStateWithLifecycle()
    val liquidAutoSwitch by liquidViewModel.liquidAutoSwitchServer.collectAsStateWithLifecycle()
    val liquidTorState by liquidViewModel.torState.collectAsStateWithLifecycle()
    val arkTorState by arkViewModel.torState.collectAsStateWithLifecycle()
    val sideSwapApiSource by liquidViewModel.sideSwapApiSource.collectAsStateWithLifecycle()
    val liquidBlockHeight by liquidViewModel.liquidBlockHeight.collectAsStateWithLifecycle()
    val liquidConnectionError by liquidViewModel.liquidConnectionError.collectAsStateWithLifecycle()
    val pendingLiquidFullSyncProgress by liquidViewModel.pendingFullSyncProgress.collectAsStateWithLifecycle()
    var holdLiquidConnectingStatus by remember { mutableStateOf(false) }
    LaunchedEffect(isLiquidConnecting, isLiquidConnected, liquidConnectionError) {
        when {
            isLiquidConnecting -> holdLiquidConnectingStatus = true
            isLiquidConnected || liquidConnectionError != null -> holdLiquidConnectingStatus = false
        }
    }
    val showLiquidConnecting = isLiquidConnecting || holdLiquidConnectingStatus
    // Liquid is available for the active wallet when:
    // - Global Layer 2 toggle is ON
    // - Per-wallet Liquid toggle is ON
    // - Wallet has a seed (BIP39) OR is a Liquid watch-only wallet (CT descriptor)
    val activeWalletObj = walletState.activeWallet
    val isActiveWalletLiquidWatchOnly = activeWalletObj?.let {
        liquidViewModel.isLiquidWatchOnly(it.id)
    } == true
    val visibleLiquidState =
        if (activeWalletObj != null && liquidState.walletId == activeWalletObj.id) {
            liquidState
        } else {
            LiquidWalletState(isInitialized = true)
        }
    val activeLayer2Provider = remember(
        activeWalletObj,
        liquidEnabledWallets,
        sparkEnabledWallets,
        arkEnabledWallets,
        lightningEnabledWallets,
        isActiveWalletLiquidWatchOnly,
        isLayer2Enabled,
        isSparkLayer2Enabled,
        isArkLayer2Enabled,
        isLightningNodeLayer2Enabled,
    ) {
        val walletId = activeWalletObj?.id
        resolveActiveLayer2Provider(
            walletId = walletId,
            arkEnabled = walletId != null &&
                (arkEnabledWallets[walletId] ?: arkViewModel.isArkEnabledForWallet(walletId)),
            arkGlobalEnabled = isArkLayer2Enabled,
            arkEligible = walletId != null && arkViewModel.isEligible(walletId),
            lightningEnabled = walletId != null &&
                (
                    lightningEnabledWallets[walletId]
                        ?: lightningNodeViewModel.isLightningNodeEnabledForWallet(walletId)
                    ),
            lightningGlobalEnabled = isLightningNodeLayer2Enabled,
            sparkEnabled = walletId != null &&
                (sparkEnabledWallets[walletId] ?: sparkViewModel.isSparkEnabledForWallet(walletId)),
            sparkGlobalEnabled = isSparkLayer2Enabled,
            liquidEnabled = walletId != null &&
                (liquidEnabledWallets[walletId] ?: liquidViewModel.isLiquidEnabledForWallet(walletId)),
            liquidGlobalEnabled = isLayer2Enabled,
            liquidWatchOnly = isActiveWalletLiquidWatchOnly,
            isWatchOnly = activeWalletObj?.isWatchOnly == true,
            isBip39Seed =
                activeWalletObj?.seedFormat == github.aeonbtc.ibiswallet.data.model.SeedFormat.BIP39,
        )
    }
    val isLiquidAvailable = remember(
        isLayer2Enabled,
        activeWalletObj,
        liquidEnabledWallets,
        isActiveWalletLiquidWatchOnly,
        activeLayer2Provider,
    ) {
        isLayer2Enabled &&
            activeWalletObj != null &&
            (!activeWalletObj.isWatchOnly || isActiveWalletLiquidWatchOnly) &&
            activeLayer2Provider == Layer2Provider.LIQUID &&
            (liquidEnabledWallets[activeWalletObj.id]
                ?: liquidViewModel.isLiquidEnabledForWallet(activeWalletObj.id))
    }
    val isSparkAvailable = remember(isSparkLayer2Enabled, activeWalletObj, sparkEnabledWallets, activeLayer2Provider) {
        isSparkLayer2Enabled &&
            activeWalletObj != null &&
            !activeWalletObj.isWatchOnly &&
            activeWalletObj.seedFormat == github.aeonbtc.ibiswallet.data.model.SeedFormat.BIP39 &&
            activeLayer2Provider == Layer2Provider.SPARK &&
            (sparkEnabledWallets[activeWalletObj.id] ?: sparkViewModel.isSparkEnabledForWallet(activeWalletObj.id))
    }
    val isArkAvailable =
        remember(isArkLayer2Enabled, activeWalletObj, arkEnabledWallets, activeLayer2Provider) {
            isArkLayer2Enabled &&
                activeWalletObj != null &&
                !activeWalletObj.isWatchOnly &&
                activeWalletObj.seedFormat == github.aeonbtc.ibiswallet.data.model.SeedFormat.BIP39 &&
                activeLayer2Provider == Layer2Provider.ARK &&
                (arkEnabledWallets[activeWalletObj.id] ?: arkViewModel.isArkEnabledForWallet(activeWalletObj.id)) &&
                arkViewModel.isEligible(activeWalletObj.id)
        }
    val isLightningAvailable =
        remember(isLightningNodeLayer2Enabled, activeWalletObj, lightningEnabledWallets, activeLayer2Provider) {
            isLightningNodeLayer2Enabled &&
                activeWalletObj != null &&
                activeLayer2Provider == Layer2Provider.LIGHTNING &&
                (
                    lightningEnabledWallets[activeWalletObj.id]
                        ?: lightningNodeViewModel.isLightningNodeEnabledForWallet(activeWalletObj.id)
                    )
        }
    val visibleSparkState =
        if (activeWalletObj != null &&
            loadedSparkWalletId == activeWalletObj.id &&
            sparkState.walletId == activeWalletObj.id
        ) {
            sparkState
        } else {
            SparkWalletState(
                walletId = activeWalletObj?.id,
                isInitialized = true,
            )
    }
    val visibleLightningState =
        if (activeWalletObj != null &&
            (loadedLightningWalletId == activeWalletObj.id || lightningNodeState.walletId == activeWalletObj.id)
        ) {
            // Prefer repository state when either loaded id or wallet-state id matches active,
            // so beginConnecting during switches is visible even if load is still in flight.
            if (lightningNodeState.walletId == activeWalletObj.id) {
                lightningNodeState
            } else {
                github.aeonbtc.ibiswallet.data.model.LightningNodeWalletState(
                    walletId = activeWalletObj.id,
                    isInitialized = true,
                    isConnecting = isLightningConnecting && loadedLightningWalletId == activeWalletObj.id,
                    connectionType = lightningNodeState.connectionType,
                )
            }
        } else {
            github.aeonbtc.ibiswallet.data.model.LightningNodeWalletState(
                walletId = activeWalletObj?.id,
                isInitialized = true,
            )
        }
    val visibleSparkConnected = isSparkConnected && loadedSparkWalletId == activeWalletObj?.id
    val visibleSparkConnecting =
        isSparkConnecting && !visibleSparkConnected && sparkState.walletId == activeWalletObj?.id
    // Show repository paint (including SecureStorage cache while connecting) as soon as
    // arkState is tagged for this wallet - do not wait for loadedArkWalletId (native open).
    val visibleArkState =
        if (activeWalletObj != null && arkState.walletId == activeWalletObj.id) {
            arkState
        } else {
            ArkWalletState(
                walletId = activeWalletObj?.id,
                isInitialized = true,
            )
        }
    // Pill = ASP / session liveness only. Do not wait on loadedArkWalletId (mailbox open).
    val visibleArkConnected =
        isArkConnected &&
            !isArkConnecting &&
            visibleArkState.walletId == activeWalletObj?.id
    val visibleArkConnecting =
        isArkConnecting &&
            !visibleArkConnected &&
            visibleArkState.walletId == activeWalletObj?.id
    val visibleLightningConnected =
        isLightningConnected &&
            loadedLightningWalletId == activeWalletObj?.id &&
            lightningNodeState.walletId == activeWalletObj?.id
    val visibleLightningConnecting =
        !visibleLightningConnected &&
            activeWalletObj != null &&
            (
                (isLightningConnecting && loadedLightningWalletId == activeWalletObj.id) ||
                    (lightningNodeState.isConnecting && lightningNodeState.walletId == activeWalletObj.id)
                )
    val isLayer2Available = isLiquidAvailable || isSparkAvailable || isArkAvailable || isLightningAvailable
    val isAnyLayer2Enabled =
        isLayer2Enabled || isSparkLayer2Enabled || isArkLayer2Enabled || isLightningNodeLayer2Enabled
    val layer2Accent =
        when (activeLayer2Provider) {
            Layer2Provider.SPARK -> SparkPurple
            Layer2Provider.LIGHTNING -> LightningYellow
            Layer2Provider.ARK -> ArkRust
            else -> LiquidTeal
        }
    val layer2Label = stringResource(R.string.loc_2f73501f)
    // Layer 2 center rail is one provider-agnostic destination; the open route re-renders for
    // whichever provider is active instead of navigating.
    val openLayer2Transfer: () -> Unit = {
        if (activeLayer2Provider != Layer2Provider.NONE) {
            navController.navigate(Screen.Layer2Center.route) {
                launchSingleTop = true
            }
        }
    }

    // Liquid Swap remains selectable so users can choose APIs from the Swap screen.
    // Lightning Node - center control is Channels (enabled whenever LN wallet is active).
    val swapEnabledForWallet =
        when (activeLayer2Provider) {
            Layer2Provider.SPARK -> isSparkAvailable
            Layer2Provider.ARK -> isArkAvailable
            Layer2Provider.LIGHTNING -> isLightningAvailable
            else -> !isActiveWalletLiquidWatchOnly
        }
    val layerSwitcherCenterMode =
        if (isLightningAvailable) {
            LayerSwitcherCenterMode.CHANNELS
        } else {
            LayerSwitcherCenterMode.SWAP
        }
    val isLayer1EnabledForWallet = !isActiveWalletLiquidWatchOnly

    LaunchedEffect(privacyMode) {
        if (privacyMode && !secureStorage.hasSeenPrivacyModeHint()) {
            showPrivacyModeHintDialog = true
        }
    }

    fun dismissPrivacyModeHint() {
        secureStorage.setHasSeenPrivacyModeHint(true)
        showPrivacyModeHintDialog = false
    }

    val initialWalletId = remember(secureStorage) { secureStorage.getActiveWalletId() }
    var pendingMainWalletId by remember { mutableStateOf(initialWalletId) }
    var pendingMainLayer by remember {
        mutableStateOf(
            initialWalletId?.let { walletId ->
                runCatching { WalletLayer.valueOf(secureStorage.getActiveLayer(walletId)) }
                    .getOrDefault(WalletLayer.LAYER1)
            } ?: WalletLayer.LAYER1,
        )
    }

    // Wallet selector dropdown state
    var walletSelectorExpanded by remember { mutableStateOf(false) }
    var hasCompletedInitialMainLoad by remember { mutableStateOf(false) }

    // PIN setup active state - hides bottom bar so Next/Confirm buttons are visible
    var isPinSetupActive by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val postNotificationsPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            if (granted) {
                viewModel.setWalletNotificationsEnabled(true)
                walletNotificationsEnabled = true
                if (!WalletNotificationHelper.areNotificationsEnabledInSystem(context)) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            walletNotificationsAndroidBlocked,
                        )
                    }
                }
            } else {
                viewModel.setWalletNotificationsEnabled(false)
                walletNotificationsEnabled = false
                scope.launch {
                    snackbarHostState.showSnackbar(
                        walletNotificationsPermissionDenied,
                    )
                }
            }
        }
    val arkAutoDbBackupFolderLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
        ) { uri ->
            if (uri != null) {
                arkViewModel.setArkAutoDbBackupFolderUri(uri)
            }
        }

    fun updateWalletNotificationsEnabled(enabled: Boolean) {
        viewModel.setWalletNotificationsEnabled(enabled)
        walletNotificationsEnabled = enabled
    }

    fun updateForegroundConnectivityEnabled(enabled: Boolean) {
        viewModel.setForegroundConnectivityEnabled(enabled)
        foregroundConnectivityEnabled = enabled
    }

    fun updateAppUpdateCheckEnabled(enabled: Boolean) {
        viewModel.setAppUpdateCheckEnabled(enabled)
        appUpdateCheckEnabled = enabled
        secureStorage.setHasSeenAppUpdateOptInPrompt(true)
    }

    fun postWalletNotification(
        key: String,
        title: String,
        body: String,
    ) {
        if (!walletNotificationsEnabled) return
        val contentLocked =
            secureStorage.getSecurityMethod() != SecureStorage.SecurityMethod.NONE &&
                !viewModel.isSessionUnlocked()
        WalletNotificationHelper.notifyWalletActivity(
            context = context,
            notificationId = key.hashCode(),
            title = title,
            body = body,
            contentLocked = contentLocked,
        )
    }

    LaunchedEffect(Unit) {
        WalletNotificationHelper.ensureChannels(context)
    }

    val handleParsedSendInput: (String) -> Unit = handleParsedSendInput@{ input ->
        val parsedInput = parseSendRecipient(input, context)
        if (isLayer2Available) {
            val providerMismatch =
                (parsedInput is ParsedSendRecipient.Spark && activeLayer2Provider != Layer2Provider.SPARK) ||
                    (parsedInput is ParsedSendRecipient.Ark && activeLayer2Provider != Layer2Provider.ARK) ||
                    (parsedInput is ParsedSendRecipient.Liquid && activeLayer2Provider != Layer2Provider.LIQUID)
            if (providerMismatch) {
                layer2RecipientValidationError(parsedInput, activeLayer2Provider, context = context)?.let { message ->
                    scope.launch {
                        snackbarHostState.showSnackbar(message)
                    }
                    return@handleParsedSendInput
                }
            }
        }
        val resolution =
            resolveSendRoute(
                input = input,
                layer1UseSats = layer1Denomination == SecureStorage.DENOMINATION_SATS,
                layer2UseSats = layer2Denomination == SecureStorage.DENOMINATION_SATS,
                isLiquidAvailable = isLayer2Available,
            )
        if (isLayer2Available) {
            liquidViewModel.setActiveLayer(resolution.route, walletState.activeWallet?.id)
        }
        if (resolution.route == WalletLayer.LAYER2) {
            when (activeLayer2Provider) {
                Layer2Provider.SPARK -> sparkViewModel.setSendDraft(resolution.draft)
                Layer2Provider.ARK -> arkViewModel.setSendDraft(resolution.draft)
                Layer2Provider.LIGHTNING -> lightningNodeViewModel.setSendDraft(resolution.draft)
                else -> liquidViewModel.updateSendDraft(resolution.draft)
            }
        } else {
            viewModel.updateSendScreenDraft(resolution.draft)
        }
        navController.navigate(Screen.Send.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    val handleLayer2SendInput: (String) -> Unit = { input ->
        if (isLayer2Available) {
            liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletState.activeWallet?.id)
            val parsed = parseSendRecipient(input, context)
            val validationError = layer2RecipientValidationError(parsed, activeLayer2Provider, context = context)
            if (validationError != null) {
                scope.launch {
                    snackbarHostState.showSnackbar(validationError)
                }
            } else {
                val draft = resolveLayer2SendDraft(
                    input = input,
                    layer2UseSats = layer2Denomination == SecureStorage.DENOMINATION_SATS,
                    provider = activeLayer2Provider,
                )
                when (activeLayer2Provider) {
                    Layer2Provider.SPARK -> sparkViewModel.setSendDraft(draft)
                    Layer2Provider.ARK -> arkViewModel.setSendDraft(draft)
                    Layer2Provider.LIGHTNING -> lightningNodeViewModel.setSendDraft(draft)
                    else -> liquidViewModel.updateSendDraft(draft)
                }
                navController.navigate(Screen.Send.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        inclusive = false
                    }
                    launchSingleTop = true
                }
            }
        } else {
            handleParsedSendInput(input)
        }
    }

    // Handle incoming send payload from external intent or NFC. External
    // requests are never applied silently - they get an explicit confirmation
    // so a link/tag cannot replace an in-progress draft under the user.
    var pendingExternalSendInput by remember { mutableStateOf<String?>(null) }
    var pendingExternalSendOrigin by remember {
        mutableStateOf(WalletViewModel.PendingSendOrigin.DEEP_LINK)
    }
    LaunchedEffect(pendingSendInput) {
        val input = pendingSendInput ?: return@LaunchedEffect
        val origin = viewModel.pendingSendOrigin.value
        viewModel.consumePendingSendInput()
        if (origin == WalletViewModel.PendingSendOrigin.USER_TYPED) {
            handleParsedSendInput(input)
        } else {
            pendingExternalSendOrigin = origin
            pendingExternalSendInput = input
        }
    }
    pendingExternalSendInput?.let { request ->
        IbisConfirmDialog(
            onDismissRequest = { pendingExternalSendInput = null },
            title =
                stringResource(
                    if (pendingExternalSendOrigin == WalletViewModel.PendingSendOrigin.NFC) {
                        R.string.send_external_origin_nfc_title
                    } else {
                        R.string.send_external_origin_link_title
                    },
                ),
            message = stringResource(R.string.send_external_origin_message),
            confirmText = stringResource(android.R.string.ok),
            dismissText = stringResource(android.R.string.cancel),
            onDismissAction = { pendingExternalSendInput = null },
            onConfirm = {
                val accepted = request
                val origin = pendingExternalSendOrigin
                pendingExternalSendInput = null
                viewModel.setSendExternalOriginNotice(origin)
                handleParsedSendInput(accepted)
            },
            body = {
                Text(
                    text = request,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            },
        )
    }

    // Close wallet picker and reset PIN setup state when navigating to a different screen
    LaunchedEffect(currentDestination?.route) {
        walletSelectorExpanded = false
        if (currentDestination?.route != Screen.Security.route) {
            isPinSetupActive = false
        }
    }

    // Check if we're on a main screen (with bottom nav)
    val isMainScreen =
        currentDestination?.route in
            listOf(
                Screen.Receive.route,
                Screen.Balance.route,
                Screen.Send.route,
                Screen.Layer2Center.route,
                Screen.Swap.route,
                Screen.SparkTransfer.route,
                Screen.ArkTransfer.route,
                Screen.LightningNodeChannels.route,
            )

    // Check if we're on a sub-screen that should show back button in main TopAppBar
    val isSubScreenWithTopBar =
        currentDestination?.route in
            listOf(
                Screen.AllAddresses.route,
                Screen.AllUtxos.route,
            )

    val requiresActiveWalletAuth =
        currentDestination?.route in
            listOf(
                Screen.Receive.route,
                Screen.Balance.route,
                Screen.Send.route,
                Screen.Layer2Center.route,
                Screen.Swap.route,
                Screen.SparkTransfer.route,
                Screen.ArkTransfer.route,
                Screen.ArkLifecycle.route,
                Screen.LightningNodeChannels.route,
                Screen.AllAddresses.route,
                Screen.AllUtxos.route,
            )

    // Get title for sub-screens
    val allAddressesTitle = stringResource(R.string.loc_ed3bf7b5)
    val allUtxosTitle = stringResource(R.string.loc_aefc2317)
    val subScreenTitle =
        when (currentDestination?.route) {
            Screen.AllAddresses.route -> allAddressesTitle
            Screen.AllUtxos.route -> allUtxosTitle
            else -> ""
        }

    var showBiometricEnrollmentWarning by remember { mutableStateOf(false) }
    val biometricUsePinLabel = stringResource(R.string.loc_10459bad)
    val biometricCancelLabel = stringResource(R.string.loc_51bac044)
    val walletUnlockSecurityRequiredMessage = stringResource(R.string.loc_7378b4ca)
    val walletLockEnableSecurityMessage = stringResource(R.string.loc_e440bb19)
    val biometricUnavailableMessage = stringResource(R.string.loc_0039435a)
    val biometricEnrollmentChangedUsePinMessage =
        stringResource(R.string.biometric_enrollment_changed_use_pin)
    val keyMaterialUnavailableMessage = stringResource(R.string.key_material_unavailable)

    // Security state - tracks whether app lock is enabled for the lock icon
    var isSecurityEnabled by remember { mutableStateOf(viewModel.isSecurityEnabled()) }
    val activity = remember(context) { context as? FragmentActivity }
    var pendingWalletUnlock by remember { mutableStateOf<PendingWalletUnlock?>(null) }
    var pendingSpendAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSensitiveAuth by remember { mutableStateOf<PendingSensitiveAuth?>(null) }
    // Held above the PIN/biometric gate: the gate replaces the whole UI tree
    // (including the Manage Wallets destination), so dialog state remembered
    // inside that screen would be discarded by the unlock callback.
    var keyMaterialToShow by remember { mutableStateOf<KeyMaterialInfo?>(null) }

    fun requireSpendAuth(action: () -> Unit) {
        if (isDuressMode) {
            // Biometric would unwrap the real spend master into the decoy session,
            // so duress spend confirmation always stays on the decoy PIN pad.
            if (viewModel.isSpendPinEnabled() || viewModel.isBiometricSpendConfirmEnabled()) {
                pendingSpendAction = action
            } else {
                action()
            }
            return
        }
        when {
            viewModel.isSpendPinEnabled() -> pendingSpendAction = action
            viewModel.isBiometricSpendConfirmEnabled() ->
                pendingSensitiveAuth =
                    PendingSensitiveAuth(
                        action = action,
                        securityMethod = SecureStorage.SecurityMethod.BIOMETRIC,
                        purpose = SensitiveAuthPurpose.SPEND,
                    )
            else -> action()
        }
    }

    fun requireSensitiveAuth(action: () -> Unit) {
        if (isDuressMode) {
            if (secureStorage.isDuressEnabled()) {
                pendingSensitiveAuth =
                    PendingSensitiveAuth(
                        action = action,
                        securityMethod = SecureStorage.SecurityMethod.PIN,
                    )
            } else {
                action()
            }
            return
        }
        when (val method = viewModel.getSecurityMethod()) {
            SecureStorage.SecurityMethod.NONE -> action()
            SecureStorage.SecurityMethod.PIN,
            SecureStorage.SecurityMethod.BIOMETRIC,
            -> {
                pendingSensitiveAuth =
                    PendingSensitiveAuth(
                        action = action,
                        securityMethod = method,
                    )
            }
        }
    }
    var authorizedLockedWalletId by remember { mutableStateOf<String?>(null) }
    var authorizedLockedWalletAtMs by remember { mutableLongStateOf(0L) }

    /**
     * Per-wallet locks are a session authorization gate, not a second
     * encryption layer. Authorization expires after [LOCKED_WALLET_AUTH_TTL_MS]
     * so an old unlock cannot silently export/sign for a locked wallet later.
     */
    fun isLockedWalletAuthorized(walletId: String): Boolean {
        if (authorizedLockedWalletId != walletId) return false
        return System.currentTimeMillis() - authorizedLockedWalletAtMs < LOCKED_WALLET_AUTH_TTL_MS
    }

    fun grantLockedWalletAuthorization(walletId: String) {
        authorizedLockedWalletId = walletId
        authorizedLockedWalletAtMs = System.currentTimeMillis()
    }

    fun clearLockedWalletAuthorization() {
        authorizedLockedWalletId = null
        authorizedLockedWalletAtMs = 0L
    }
    var lastProcessedAppUnlockCounter by remember { mutableIntStateOf(0) }
    var showServerStatusDialog by remember { mutableStateOf(false) }
    var hideFullSyncDialog by remember { mutableStateOf(false) }
    var hideLiquidFullSyncDialog by remember { mutableStateOf(false) }
    var showWelcomeDialog by remember {
        mutableStateOf(!secureStorage.hasSeenWelcome())
    }
    var showAppUpdateOptInDialog by remember {
        mutableStateOf(
            secureStorage.hasSeenWelcome() &&
                !secureStorage.hasSeenAppUpdateOptInPrompt() &&
                !viewModel.isAppUpdateCheckEnabled(),
        )
    }
    var showLiquidEnableInfoDialog by remember { mutableStateOf(false) }
    var showSparkEnableInfoDialog by remember { mutableStateOf(false) }
    var showLightningNodeEnableInfoDialog by remember { mutableStateOf(false) }
    var showArkEnableInfoDialog by remember { mutableStateOf(false) }
    var isBoardingArkOnchain by remember { mutableStateOf(false) }
    var arkReceiveInitialKind by remember {
        mutableStateOf(ArkReceiveKind.ARK_ADDRESS)
    }

    fun showSparkEnableInfoDialogIfNeeded() {
        if (!secureStorage.hasSeenSparkEnableInfo()) {
            secureStorage.setHasSeenSparkEnableInfo(true)
            showSparkEnableInfoDialog = true
        }
    }

    fun showLightningNodeEnableInfoDialogIfNeeded() {
        if (!secureStorage.hasSeenLightningNodeEnableInfo()) {
            secureStorage.setHasSeenLightningNodeEnableInfo(true)
            showLightningNodeEnableInfoDialog = true
        }
    }

    fun showArkEnableInfoDialogIfNeeded() {
        if (!secureStorage.hasSeenArkEnableInfo()) {
            secureStorage.setHasSeenArkEnableInfo(true)
            showArkEnableInfoDialog = true
        }
    }

    val electrumConfig = serversState.servers.find { it.id == serversState.activeServerId }
    val liquidElectrumConfig = liquidServersState.servers.find {
        it.id == liquidServersState.activeServerId
    }

    // Certificate TOFU dialog
    certDialogState?.let { state ->
        CertificateDialog(
            state = state,
            onAccept = { viewModel.acceptCertificate() },
            onReject = { viewModel.rejectCertificate() },
        )
    }
    if (certDialogState == null) {
        liquidCertDialogState?.let { state ->
            CertificateDialog(
                state = state,
                onAccept = { liquidViewModel.acceptCertificate() },
                onReject = { liquidViewModel.rejectCertificate() },
            )
        }
    }

    LaunchedEffect(walletState.isFullSyncing) {
        if (!walletState.isFullSyncing) {
            hideFullSyncDialog = false
        }
    }

    LaunchedEffect(liquidState.isFullSyncing) {
        if (!liquidState.isFullSyncing) {
            hideLiquidFullSyncDialog = false
        }
    }

    if (walletState.isFullSyncing && !hideFullSyncDialog) {
        FullSyncProgressDialog(
            walletName = walletState.activeWallet?.name,
            progress = walletState.syncProgress,
            onCancel = { viewModel.cancelFullSync() },
            onClose = { hideFullSyncDialog = true },
        )
    } else if ((liquidState.isFullSyncing || pendingLiquidFullSyncProgress != null) && !hideLiquidFullSyncDialog) {
        FullSyncProgressDialog(
            walletName = walletState.activeWallet?.name,
            progress = liquidState.syncProgress ?: pendingLiquidFullSyncProgress,
            accentColor = LiquidTeal,
            onCancel = { liquidViewModel.cancelFullSync() },
            onClose = { hideLiquidFullSyncDialog = true },
        )
    }

    if (showWelcomeDialog) {
        WelcomeDialog(
            currentAppLocale = appLocale,
            onAppLocaleChange = { viewModel.setAppLocale(it) },
            currentThemeMode = themeMode,
            onThemeModeChange = { viewModel.setThemeMode(it) },
            currentBalanceDateFormat = balanceDateFormat,
            onBalanceDateFormatChange = { viewModel.setBalanceDateFormat(it) },
            currentTypeface = typeface,
            onTypefaceChange = { viewModel.setTypeface(it) },
            initialAppUpdateCheckEnabled = appUpdateCheckEnabled,
            onDismiss = { enabled ->
                updateAppUpdateCheckEnabled(enabled)
                showWelcomeDialog = false
                secureStorage.setHasSeenWelcome(true)
            },
        )
    }

    if (showAppUpdateOptInDialog && !showWelcomeDialog) {
        IbisConfirmDialog(
            onDismissRequest = {
                secureStorage.setHasSeenAppUpdateOptInPrompt(true)
                showAppUpdateOptInDialog = false
            },
            title = stringResource(R.string.app_update_opt_in_title),
            message = stringResource(R.string.app_update_opt_in_message),
            confirmText = stringResource(R.string.app_update_opt_in_enable),
            dismissText = stringResource(R.string.app_update_opt_in_not_now),
            onDismissAction = {
                secureStorage.setHasSeenAppUpdateOptInPrompt(true)
                showAppUpdateOptInDialog = false
            },
            onConfirm = {
                updateAppUpdateCheckEnabled(true)
                showAppUpdateOptInDialog = false
            },
        )
    }

    if (showLiquidEnableInfoDialog) {
        IbisInfoDialog(
            onDismissRequest = { showLiquidEnableInfoDialog = false },
            title = stringResource(R.string.liquid_enable_info_title),
            message = stringResource(R.string.liquid_enable_info_message),
            confirmText = stringResource(R.string.liquid_enable_info_confirm),
            accentColor = LiquidTeal,
        )
    }

    if (showSparkEnableInfoDialog) {
        IbisInfoDialog(
            onDismissRequest = { showSparkEnableInfoDialog = false },
            title = stringResource(R.string.spark_enable_info_title),
            message = stringResource(R.string.spark_enable_info_message),
            confirmText = stringResource(R.string.spark_enable_info_confirm),
            accentColor = SparkPurple,
        )
    }

    if (showLightningNodeEnableInfoDialog) {
        IbisInfoDialog(
            onDismissRequest = { showLightningNodeEnableInfoDialog = false },
            title = stringResource(R.string.ln_node_enable_info_title),
            message = stringResource(R.string.ln_node_enable_info_message),
            confirmText = stringResource(R.string.ln_node_enable_info_confirm),
            accentColor = LightningYellow,
        )
    }

    if (showArkEnableInfoDialog) {
        IbisInfoDialog(
            onDismissRequest = { showArkEnableInfoDialog = false },
            title = stringResource(R.string.ark_enable_info_title),
            message = stringResource(R.string.ark_enable_info_message),
            confirmText = stringResource(R.string.ark_enable_info_confirm),
            accentColor = ArkRust,
        )
    }

    if (showPrivacyModeHintDialog) {
        IbisConfirmDialog(
            onDismissRequest = { dismissPrivacyModeHint() },
            title = stringResource(R.string.privacy_mode_hint_title),
            message = stringResource(R.string.privacy_mode_hint_message),
            confirmText = stringResource(R.string.liquid_enable_info_confirm),
            showDismissButton = false,
            onConfirm = { dismissPrivacyModeHint() },
        )
    }

    appUpdatePrompt?.let { prompt ->
        var changelogExpanded by remember(prompt.latestVersionName) { mutableStateOf(false) }
        var changelogOverflows by remember(prompt.latestVersionName) { mutableStateOf(false) }
        val releaseNotes = prompt.releaseNotes.trim()
        val formattedReleaseNotes =
            remember(releaseNotes) {
                if (releaseNotes.isEmpty()) {
                    null
                } else {
                    ReleaseNotesFormatter.toAnnotatedString(releaseNotes)
                }
            }
        val hasInAppApk = prompt.apkUrl != null
        val download = appUpdateDownload
        val isDownloading = download is AppUpdateDownloadState.Downloading
        var verifyingInstall by remember(prompt.latestVersionName) { mutableStateOf(false) }
        val downloadPercent =
            (download as? AppUpdateDownloadState.Downloading)
                ?.progress?.times(100)?.toInt() ?: 0
        val openReleasePage = {
            viewModel.dismissAppUpdatePromptAndDownload()
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, prompt.releaseUrl.toUri()))
            }
        }
        IbisConfirmDialog(
            onDismissRequest = {
                if (hasInAppApk) {
                    viewModel.dismissAppUpdatePromptAndDownload()
                } else {
                    viewModel.dismissAppUpdatePrompt()
                }
            },
            title = stringResource(R.string.update_popup_title),
            message = stringResource(R.string.update_popup_message, prompt.latestVersionName),
            confirmText =
                when {
                    !hasInAppApk -> stringResource(R.string.update_popup_view)
                    download is AppUpdateDownloadState.Ready -> stringResource(R.string.update_popup_install)
                    isDownloading -> stringResource(R.string.update_popup_downloading_format, downloadPercent)
                    else -> stringResource(R.string.update_popup_download)
                },
            dismissText = stringResource(R.string.update_popup_close),
            neutralText = if (hasInAppApk) stringResource(R.string.update_popup_github) else null,
            onNeutralAction = { openReleasePage() },
            onDismissAction = {
                if (hasInAppApk) {
                    viewModel.dismissAppUpdatePromptAndDownload()
                } else {
                    viewModel.dismissAppUpdatePrompt()
                }
            },
            confirmEnabled = !isDownloading && !verifyingInstall,
            properties = DialogProperties(usePlatformDefaultWidth = false),
            maxWidth = 720.dp,
            compactActions = true,
            onConfirm = {
                if (!hasInAppApk) {
                    openReleasePage()
                } else {
                    when (val state = download) {
                        is AppUpdateDownloadState.Ready -> {
                            if (!state.apkFile.exists()) {
                                viewModel.startAppUpdateDownload()
                            } else if (!verifyingInstall) {
                                // Verification digests the whole APK, so keep it off the main thread.
                                verifyingInstall = true
                                scope.launch {
                                    val verification = viewModel.verifyReadyAppUpdate()
                                    verifyingInstall = false
                                    if (verification == AppUpdateInstaller.VerifyResult.Verified) {
                                        runCatching {
                                            if (!AppUpdateInstaller.canRequestInstalls(context)) {
                                                context.startActivity(
                                                    AppUpdateInstaller.unknownSourcesIntent(context),
                                                )
                                            } else {
                                                context.startActivity(
                                                    AppUpdateInstaller.installIntent(context, state.apkFile),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is AppUpdateDownloadState.Downloading -> Unit

                        else -> viewModel.startAppUpdateDownload()
                    }
                }
            },
            body =
                if (releaseNotes.isNotEmpty() || hasInAppApk) {
                    {
                        if (releaseNotes.isNotEmpty()) {
                            HorizontalDivider(color = BorderColor)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.update_popup_changelog),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = formattedReleaseNotes ?: AnnotatedString(releaseNotes),
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = if (changelogExpanded) Int.MAX_VALUE else 6,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { result ->
                                    if (!changelogExpanded) {
                                        changelogOverflows = result.hasVisualOverflow
                                    }
                                },
                            )
                            if (changelogOverflows || changelogExpanded) {
                                TextButton(
                                    onClick = { changelogExpanded = !changelogExpanded },
                                    modifier = Modifier.padding(top = 4.dp),
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                if (changelogExpanded) {
                                                    R.string.update_popup_changelog_show_less
                                                } else {
                                                    R.string.update_popup_changelog_show_more
                                                },
                                            ),
                                        color = BitcoinOrange,
                                    )
                                }
                            }
                        }
                        if (hasInAppApk) {
                            Spacer(modifier = Modifier.height(8.dp))
                            when (val state = download) {
                                is AppUpdateDownloadState.Downloading -> {
                                    LinearProgressIndicator(
                                        progress = { state.progress },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = BitcoinOrange,
                                    )
                                }

                                is AppUpdateDownloadState.Error -> {
                                    Text(
                                        text = stringResource(R.string.update_popup_download_failed),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRed,
                                    )
                                }

                                is AppUpdateDownloadState.Invalid -> {
                                    Text(
                                        text =
                                            stringResource(
                                                when (state.reason) {
                                                    AppUpdateInstaller.VerifyResult.PackageMismatch ->
                                                        R.string.update_popup_invalid_package
                                                    AppUpdateInstaller.VerifyResult.SignerMismatch ->
                                                        R.string.update_popup_invalid_signer
                                                    AppUpdateInstaller.VerifyResult.NotNewer ->
                                                        R.string.update_popup_invalid_version
                                                    else -> R.string.update_popup_invalid_download
                                                },
                                            ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ErrorRed,
                                    )
                                }

                                else -> Unit
                            }
                        }
                    }
                } else {
                    null
                },
        )
    }

    // Filter wallets based on duress mode:
    // - In duress mode - show only the duress wallet
    // - Not in duress mode - hide the duress wallet
    val duressWalletId = remember(isDuressMode) { viewModel.getDuressWalletId() }
    val filteredWallets =
        remember(walletState.wallets, isDuressMode, duressWalletId) {
            if (isDuressMode) {
                walletState.wallets.filter { it.id == duressWalletId }
            } else {
                walletState.wallets.filter { it.id != duressWalletId }
            }
        }

    // Existing wallet names for auto-naming - use filtered list so hidden wallets
    // cannot impress on SegWit_2-style counters in the opposite persona.
    val existingWalletNames =
        remember(filteredWallets) { filteredWallets.map { it.name } }

    // Seed wallets that can contribute a BIP48 account key as a cosigner.
    val multisigSignerWallets =
        remember(filteredWallets) {
            // Existence check (no decrypt) so xprv-only imports never appear as eligible.
            filteredWallets
                .filter { wallet -> viewModel.canSignMultisigCosigner(wallet.id) }
                .map { wallet -> MultisigSignerWallet(wallet.id, wallet.name) }
        }

    // Build wallet list for ManageWallets screen from filtered wallets
    val activeWalletId = walletState.activeWallet?.id
    val effectiveWalletLastFullSyncTimes =
        remember(walletState.wallets, walletLastFullSyncTimes, walletState.lastSyncTimestamp) {
            walletState.wallets.associate { storedWallet ->
                storedWallet.id to
                    (
                        walletLastFullSyncTimes[storedWallet.id]
                            ?: viewModel.getLastFullSyncTime(storedWallet.id)
                    )
            }
        }
    val lightningNodeTitle = stringResource(R.string.ln_node_title)
    val lightningListCopy =
        github.aeonbtc.ibiswallet.data.model.LightningNodeListCopy(
            serverFormat = stringResource(R.string.ln_node_list_server_format),
            serverNotConfigured = stringResource(R.string.ln_node_list_server_not_configured),
            portFormat = stringResource(R.string.ln_node_list_port_format),
            relayFormat = stringResource(R.string.ln_node_list_relay_format),
            configured = stringResource(R.string.ln_node_list_configured),
            notConfigured = stringResource(R.string.ln_node_list_not_configured),
            modeHttp = stringResource(R.string.ln_node_list_mode_http),
            modeSsl = stringResource(R.string.ln_node_list_mode_ssl),
            modeSslPin = stringResource(R.string.ln_node_list_mode_ssl_pin),
            pubkeyFormat = stringResource(R.string.ln_node_list_pubkey_format),
            addressFormat = stringResource(R.string.ln_node_list_address_format),
        )
    val wallets =
        remember(
            filteredWallets,
            activeWalletId,
            liquidGapLimits,
            effectiveWalletLastFullSyncTimes,
            lightningNodeTitle,
            lightningListCopy,
            lightningConfigRevision,
        ) {
            filteredWallets.map { storedWallet ->
                val isWatchAddress = storedWallet.derivationPath == "single" && storedWallet.isWatchOnly
                val isPrivateKey = storedWallet.derivationPath == "single" && !storedWallet.isWatchOnly
                val isMultisig = storedWallet.policyType == WalletPolicyType.MULTISIG
                val isLnNode =
                    storedWallet.walletKind == github.aeonbtc.ibiswallet.data.model.WalletKind.LIGHTNING_NODE
                val lnConfig =
                    if (isLnNode) {
                        lightningNodeViewModel.getConfig(storedWallet.id)
                    } else {
                        null
                    }
                WalletInfo(
                    id = storedWallet.id,
                    name = storedWallet.name,
                    type =
                        if (isLnNode) {
                            "lightning_node"
                        } else if (isMultisig) {
                            "multisig"
                        } else {
                            storedWallet.addressType.name.lowercase()
                        },
                    typeDescription =
                        if (isLnNode) {
                            lnConfig?.listTypeLabel(lightningNodeTitle) ?: lightningNodeTitle
                        } else if (isMultisig) {
                            "${storedWallet.multisigThreshold ?: 0}-of-${storedWallet.multisigTotalCosigners ?: 0}"
                        } else {
                            storedWallet.addressType.displayName
                        },
                    derivationPath = storedWallet.derivationPath,
                    seedFormat = storedWallet.seedFormat,
                    isActive = storedWallet.id == activeWalletId,
                    isWatchOnly = storedWallet.isWatchOnly,
                    isLocked = storedWallet.isLocked,
                    isWatchAddress = isWatchAddress,
                    isPrivateKey = isPrivateKey,
                    isMultisig = isMultisig,
                    lastFullSyncTime = effectiveWalletLastFullSyncTimes[storedWallet.id],
                    masterFingerprint = storedWallet.masterFingerprint,
                    gapLimit = storedWallet.gapLimit,
                    liquidGapLimit = liquidViewModel.getLiquidGapLimit(storedWallet.id),
                    isLiquidWatchOnly = liquidViewModel.isLiquidWatchOnly(storedWallet.id),
                    isLightningNode = isLnNode,
                    canEditDerivationPath = viewModel.canEditDerivationPath(storedWallet.id),
                    lightningTypeLabel = lnConfig?.listTypeLabel(lightningNodeTitle),
                    lightningDetail = lnConfig?.listDetailLine(lightningListCopy),
                    lightningPort = lnConfig?.listPortLine(lightningListCopy),
                    lightningMeta = lnConfig?.listMetaLine(lightningListCopy),
                )
            }
        }

    fun completeWalletSelection(request: PendingWalletUnlock) {
        if (request.isLocked) {
            grantLockedWalletAuthorization(request.walletId)
        } else {
            clearLockedWalletAuthorization()
        }
        pendingMainWalletId = request.walletId
        pendingMainLayer = request.targetLayer
        liquidViewModel.setActiveLayer(request.targetLayer)
        if (request.walletId != activeWalletId) {
            viewModel.switchWallet(request.walletId)
        }
        if (request.navigateToBalance) {
            navController.navigate(Screen.Balance.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    inclusive = false
                }
                launchSingleTop = true
            }
        }
    }

    fun navigateToBalanceAfterPayment(refresh: () -> Unit) {
        refresh()
        navController.navigate(Screen.Balance.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    fun walletUnlockSecurityMethod(): SecureStorage.SecurityMethod {
        if (isDuressMode) {
            return if (secureStorage.isDuressEnabled()) {
                SecureStorage.SecurityMethod.PIN
            } else {
                SecureStorage.SecurityMethod.NONE
            }
        }
        return viewModel.getSecurityMethod()
    }

    fun requestWalletSelection(walletId: String, navigateToBalance: Boolean = false) {
        val wallet = filteredWallets.find { it.id == walletId } ?: return
        val isWalletLiquidWatchOnly = liquidViewModel.isLiquidWatchOnly(walletId)
        val isWalletLiquidEnabled =
            liquidEnabledWallets[walletId] ?: liquidViewModel.isLiquidEnabledForWallet(walletId)
        val targetLayer =
            if (isLayer2Enabled && isWalletLiquidWatchOnly && isWalletLiquidEnabled) {
                WalletLayer.LAYER2
            } else {
                runCatching { WalletLayer.valueOf(secureStorage.getActiveLayer(walletId)) }
                    .getOrDefault(WalletLayer.LAYER1)
            }
        val request =
            PendingWalletUnlock(
                walletId = walletId,
                walletName = wallet.name,
                isLocked = wallet.isLocked,
                purpose = WalletAuthPurpose.OPEN_WALLET,
                targetLayer = targetLayer,
                navigateToBalance = navigateToBalance,
                securityMethod = walletUnlockSecurityMethod(),
            )

        val needsAuth = wallet.isLocked && !isLockedWalletAuthorized(walletId)
        if (!needsAuth) {
            completeWalletSelection(request)
            return
        }

        if (request.securityMethod == SecureStorage.SecurityMethod.NONE) {
            scope.launch {
                snackbarHostState.showSnackbar(walletUnlockSecurityRequiredMessage)
            }
            return
        }

        pendingWalletUnlock = request
    }

    fun requestDisableWalletLock(walletId: String) {
        val wallet = filteredWallets.find { it.id == walletId } ?: return
        val request =
            PendingWalletUnlock(
                walletId = walletId,
                walletName = wallet.name,
                isLocked = wallet.isLocked,
                purpose = WalletAuthPurpose.DISABLE_LOCK,
                targetLayer = pendingMainLayer,
                navigateToBalance = false,
                securityMethod = walletUnlockSecurityMethod(),
            )

        if (request.securityMethod == SecureStorage.SecurityMethod.NONE) {
            viewModel.setWalletLocked(walletId, false)
            if (authorizedLockedWalletId == walletId) {
                clearLockedWalletAuthorization()
            }
            return
        }

        pendingWalletUnlock = request
    }

    fun enableWalletLock(walletId: String) {
        if (!isSecurityEnabled) {
            scope.launch {
                snackbarHostState.showSnackbar(walletLockEnableSecurityMessage)
            }
            return
        }

        val isActiveWallet = walletId == activeWalletId
        if (!isActiveWallet) {
            viewModel.setWalletLocked(walletId, true)
            return
        }

        authorizedLockedWalletId = null
        authorizedLockedWalletAtMs = 0L
        pendingWalletUnlock = null

        val fallbackWalletId =
            filteredWallets.firstOrNull { it.id != walletId && !it.isLocked }?.id

        if (fallbackWalletId != null) {
            requestWalletSelection(fallbackWalletId)
        } else {
            pendingMainWalletId = null
            pendingMainLayer = WalletLayer.LAYER1
            liquidViewModel.setActiveLayer(WalletLayer.LAYER1)
            navController.navigate(Screen.ManageWallets.route) {
                launchSingleTop = true
            }
        }

        viewModel.setWalletLocked(walletId, true)
    }

    fun completeWalletAuth(request: PendingWalletUnlock) {
        when (request.purpose) {
            WalletAuthPurpose.OPEN_WALLET -> completeWalletSelection(request)
            WalletAuthPurpose.DISABLE_LOCK -> {
                if (authorizedLockedWalletId == request.walletId) {
                    clearLockedWalletAuthorization()
                }
                viewModel.setWalletLocked(request.walletId, false)
            }
        }
    }

    fun cancelWalletUnlock(request: PendingWalletUnlock) {
        pendingWalletUnlock = null
        if (request.purpose == WalletAuthPurpose.OPEN_WALLET &&
            request.walletId == activeWalletId &&
            currentDestination?.route != Screen.ManageWallets.route
        ) {
            navController.navigate(Screen.ManageWallets.route) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(appUnlockCounter, activeWalletId, walletState.activeWallet?.isLocked) {
        val activeWallet = walletState.activeWallet ?: return@LaunchedEffect
        if (appUnlockCounter == 0 || appUnlockCounter == lastProcessedAppUnlockCounter) return@LaunchedEffect
        if (activeWallet.isLocked) {
            grantLockedWalletAuthorization(activeWallet.id)
        }
        lastProcessedAppUnlockCounter = appUnlockCounter
    }

    LaunchedEffect(activeWalletId, walletState.activeWallet?.isLocked, authorizedLockedWalletId, requiresActiveWalletAuth) {
        val activeWallet = walletState.activeWallet ?: return@LaunchedEffect
        if (!requiresActiveWalletAuth) return@LaunchedEffect
        if (!activeWallet.isLocked) return@LaunchedEffect
        if (pendingMainWalletId != null && pendingMainWalletId != activeWallet.id) return@LaunchedEffect
        if (isLockedWalletAuthorized(activeWallet.id) || pendingWalletUnlock?.walletId == activeWallet.id) return@LaunchedEffect
        requestWalletSelection(activeWallet.id)
    }

    pendingWalletUnlock?.let { request ->
        if (request.securityMethod == SecureStorage.SecurityMethod.PIN) {
            LockScreen(
                securityMethod = SecureStorage.SecurityMethod.PIN,
                randomizePinPad = secureStorage.getRandomizePinPad(),
                isBiometricAvailable = false,
                onBiometricRequest = {},
                onPinEntered = { pin ->
                    // Persona-scoped PIN - in duress only the decoy PIN works so a
                    // second code never proves dual-wallet setup under coercion.
                    val unlocked =
                        withContext(Dispatchers.Default) {
                            if (isDuressMode) {
                                secureStorage.isDuressEnabled() &&
                                    secureStorage.verifyDuressPin(pin, incrementFailedAttempts = true)
                            } else {
                                secureStorage.verifyPin(pin)
                            }
                        }
                    if (unlocked) {
                        pendingWalletUnlock = null
                        completeWalletAuth(request)
                        true
                    } else {
                        if (secureStorage.shouldAutoWipe()) onAutoWipe()
                        false
                    }
                },
            )
            return
        }
    }

    pendingSpendAction?.let { spendAction ->
        val spendPinPrompt = stringResource(R.string.security_spend_pin_prompt)
        LockScreen(
            securityMethod = SecureStorage.SecurityMethod.PIN,
            randomizePinPad = secureStorage.getRandomizePinPad(),
            isBiometricAvailable = false,
            onBiometricRequest = {},
            promptMessage = spendPinPrompt,
            onCancel = { pendingSpendAction = null },
            onPinEntered = { pin ->
                val unlocked =
                    withContext(Dispatchers.Default) {
                        if (isDuressMode) {
                            secureStorage.isDuressEnabled() &&
                                secureStorage.verifyDuressPin(pin, incrementFailedAttempts = true)
                        } else {
                            secureStorage.verifyPin(pin)
                        }
                    }
                    if (unlocked) {
                        pendingSpendAction = null
                        spendAction()
                        true
                    } else {
                        if (secureStorage.shouldAutoWipe()) onAutoWipe()
                        false
                    }
                },
            )
            return
    }

    pendingSensitiveAuth?.let { request ->
        if (request.securityMethod == SecureStorage.SecurityMethod.PIN) {
            val viewKeyMaterialPinPrompt = stringResource(R.string.security_view_key_material_pin_prompt)
            LockScreen(
                securityMethod = SecureStorage.SecurityMethod.PIN,
                randomizePinPad = secureStorage.getRandomizePinPad(),
                isBiometricAvailable = false,
                onBiometricRequest = {},
                promptMessage = viewKeyMaterialPinPrompt,
                onCancel = { pendingSensitiveAuth = null },
                onPinEntered = { pin ->
                    val unlocked =
                        withContext(Dispatchers.Default) {
                            if (isDuressMode) {
                                secureStorage.isDuressEnabled() &&
                                    secureStorage.verifyDuressPin(pin, incrementFailedAttempts = true)
                            } else {
                                secureStorage.verifyPin(pin)
                            }
                        }
                    if (unlocked) {
                        pendingSensitiveAuth = null
                        request.action()
                        true
                    } else {
                        if (secureStorage.shouldAutoWipe()) onAutoWipe()
                        false
                    }
                },
            )
            return
        }
    }

    LaunchedEffect(pendingWalletUnlock?.id, pendingWalletUnlock?.securityMethod) {
        val request = pendingWalletUnlock ?: return@LaunchedEffect
        if (request.securityMethod != SecureStorage.SecurityMethod.BIOMETRIC) return@LaunchedEffect
        if (activity == null) {
            pendingWalletUnlock = null
            snackbarHostState.showSnackbar(biometricUnavailableMessage)
            return@LaunchedEffect
        }
        val promptTitle =
            if (request.purpose == WalletAuthPurpose.DISABLE_LOCK) {
                activity.getString(R.string.loc_5a6ca12a)
            } else {
                activity.getString(R.string.loc_4d44286e)
            }
        val promptSubtitle =
            if (request.purpose == WalletAuthPurpose.DISABLE_LOCK) {
                activity.getString(R.string.loc_b1d09d26)
            } else {
                activity.getString(R.string.loc_b543e2d2)
            }
        // Real PIN is hidden when duress is enabled (probing it in normal mode would
        // distinguish real vs decoy by PIN acceptance on biometric prompts).
        val canFallBackToPin = secureStorage.hasPinCode() && !secureStorage.isDuressEnabled()
        val promptNegativeText =
            if (canFallBackToPin) biometricUsePinLabel else biometricCancelLabel
        val prompt =
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        if (result.cryptoObject == null) {
                            pendingWalletUnlock = null
                            scope.launch {
                                snackbarHostState.showSnackbar(biometricUnavailableMessage)
                            }
                            return
                        }
                        runCatching {
                            result.cryptoObject?.cipher?.let(secureStorage::unlockSpendSecretsWithBiometric)
                        }.onFailure { error ->
                            pendingWalletUnlock = null
                            if (canFallBackToPin) {
                                // Fall back to the PIN pad (re-baselines the tripwire if
                                // enrollment changed, or unlocks when the biometric key is dead).
                                pendingWalletUnlock =
                                    request.copy(securityMethod = SecureStorage.SecurityMethod.PIN)
                                val message =
                                    if (error is SecureStorage.BiometricEnrollmentChangedException) {
                                        biometricEnrollmentChangedUsePinMessage
                                    } else {
                                        biometricUnavailableMessage
                                    }
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar(biometricUnavailableMessage)
                                }
                            }
                            return
                        }
                        pendingWalletUnlock = null
                        if (secureStorage.consumeBiometricEnrollmentWarning()) {
                            showBiometricEnrollmentWarning = true
                        }
                        completeWalletAuth(request)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        if (canFallBackToPin &&
                            (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                                errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT)
                        ) {
                            pendingWalletUnlock =
                                request.copy(securityMethod = SecureStorage.SecurityMethod.PIN)
                        } else {
                            cancelWalletUnlock(request)
                        }
                    }
                },
            )
        val promptInfo =
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(promptTitle)
                .setSubtitle(promptSubtitle)
                .setNegativeButtonText(promptNegativeText)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
        val cryptoObject =
            withContext(Dispatchers.Default) {
                runCatching { secureStorage.createSpendSecretBiometricCryptoObject() }.getOrNull()
            }
        if (cryptoObject == null) {
            if (canFallBackToPin) {
                pendingWalletUnlock =
                    request.copy(securityMethod = SecureStorage.SecurityMethod.PIN)
                snackbarHostState.showSnackbar(biometricUnavailableMessage)
            } else {
                cancelWalletUnlock(request)
                snackbarHostState.showSnackbar(biometricUnavailableMessage)
            }
            return@LaunchedEffect
        }
        prompt.authenticate(promptInfo, cryptoObject)
    }

    LaunchedEffect(pendingSensitiveAuth?.id, pendingSensitiveAuth?.securityMethod) {
        val request = pendingSensitiveAuth ?: return@LaunchedEffect
        if (request.securityMethod != SecureStorage.SecurityMethod.BIOMETRIC) return@LaunchedEffect
        if (activity == null) {
            pendingSensitiveAuth = null
            snackbarHostState.showSnackbar(biometricUnavailableMessage)
            return@LaunchedEffect
        }
        val promptTitle =
            when (request.purpose) {
                SensitiveAuthPurpose.KEY_MATERIAL -> activity.getString(R.string.loc_85a65da2)
                SensitiveAuthPurpose.SPEND -> activity.getString(R.string.security_biometric_spend_prompt_title)
                SensitiveAuthPurpose.DISABLE_PIN -> activity.getString(R.string.security_disable_pin_title)
            }
        val promptSubtitle =
            when (request.purpose) {
                SensitiveAuthPurpose.KEY_MATERIAL ->
                    activity.getString(R.string.security_view_key_material_biometric_subtitle)
                SensitiveAuthPurpose.SPEND ->
                    activity.getString(R.string.security_biometric_spend_prompt_subtitle)
                SensitiveAuthPurpose.DISABLE_PIN ->
                    activity.getString(R.string.security_disable_pin_biometric_subtitle)
            }
        // DISABLE_PIN must prove biometric itself works - never fall back to PIN there.
        // Also disallow real-PIN fallback when duress is enabled so the real PIN stays hidden.
        val canFallBackToPin =
            request.purpose != SensitiveAuthPurpose.DISABLE_PIN &&
                secureStorage.hasPinCode() &&
                !secureStorage.isDuressEnabled()
        val promptNegativeText =
            if (canFallBackToPin) biometricUsePinLabel else biometricCancelLabel
        val prompt =
            BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        if (result.cryptoObject == null) {
                            pendingSensitiveAuth = null
                            scope.launch {
                                snackbarHostState.showSnackbar(biometricUnavailableMessage)
                            }
                            return
                        }
                        runCatching {
                            result.cryptoObject?.cipher?.let(secureStorage::unlockSpendSecretsWithBiometric)
                        }.onFailure { error ->
                            val currentRequest = pendingSensitiveAuth
                            pendingSensitiveAuth = null
                            if (canFallBackToPin && currentRequest != null) {
                                // Route the spend or key-material request to the PIN pad so
                                // PIN verification re-baselines the tripwire or completes auth
                                // when the biometric key is unavailable.
                                when (currentRequest.purpose) {
                                    SensitiveAuthPurpose.SPEND ->
                                        pendingSpendAction = currentRequest.action
                                    SensitiveAuthPurpose.KEY_MATERIAL ->
                                        pendingSensitiveAuth =
                                            currentRequest.copy(
                                                securityMethod = SecureStorage.SecurityMethod.PIN,
                                            )
                                    SensitiveAuthPurpose.DISABLE_PIN,
                                    -> Unit
                                }
                                val message =
                                    if (error is SecureStorage.BiometricEnrollmentChangedException) {
                                        biometricEnrollmentChangedUsePinMessage
                                    } else {
                                        biometricUnavailableMessage
                                    }
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar(biometricUnavailableMessage)
                                }
                            }
                            return
                        }
                        val action = pendingSensitiveAuth?.action
                        pendingSensitiveAuth = null
                        if (secureStorage.consumeBiometricEnrollmentWarning()) {
                            showBiometricEnrollmentWarning = true
                        }
                        action?.invoke()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        val currentRequest = pendingSensitiveAuth
                        pendingSensitiveAuth = null
                        if (canFallBackToPin &&
                            currentRequest != null &&
                            (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                                errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT)
                        ) {
                            when (currentRequest.purpose) {
                                SensitiveAuthPurpose.SPEND ->
                                    pendingSpendAction = currentRequest.action
                                SensitiveAuthPurpose.KEY_MATERIAL ->
                                    pendingSensitiveAuth =
                                        currentRequest.copy(
                                            securityMethod = SecureStorage.SecurityMethod.PIN,
                                        )
                                SensitiveAuthPurpose.DISABLE_PIN,
                                -> Unit
                            }
                        }
                    }
                },
            )
        val promptInfo =
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(promptTitle)
                .setSubtitle(promptSubtitle)
                .setNegativeButtonText(promptNegativeText)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .build()
        val cryptoObject =
            withContext(Dispatchers.Default) {
                runCatching { secureStorage.createSpendSecretBiometricCryptoObject() }.getOrNull()
            }
        if (cryptoObject == null) {
            pendingSensitiveAuth = null
            if (canFallBackToPin) {
                when (request.purpose) {
                    SensitiveAuthPurpose.SPEND -> pendingSpendAction = request.action
                    SensitiveAuthPurpose.KEY_MATERIAL ->
                        pendingSensitiveAuth =
                            request.copy(securityMethod = SecureStorage.SecurityMethod.PIN)
                    SensitiveAuthPurpose.DISABLE_PIN -> Unit
                }
            }
            snackbarHostState.showSnackbar(biometricUnavailableMessage)
            return@LaunchedEffect
        }
        prompt.authenticate(promptInfo, cryptoObject)
    }

    if (showBiometricEnrollmentWarning) {
        IbisInfoDialog(
            onDismissRequest = { showBiometricEnrollmentWarning = false },
            title = stringResource(R.string.biometric_enrollment_changed_title),
            message = stringResource(R.string.biometric_enrollment_changed_message),
            confirmText = stringResource(R.string.biometric_enrollment_changed_dismiss),
            accentColor = BitcoinOrange,
        )
    }

    // Get string resources for use in event handling
    val walletAddedMessage = stringResource(R.string.wallet_added)
    val lightningNodeWalletAddedFormat = stringResource(R.string.ln_node_wallet_added_format)
    val walletOperationFailedMessage = stringResource(R.string.wallet_operation_failed)
    val transactionSentMessage = stringResource(R.string.loc_54947bc7)
    val walletExportedMessage = stringResource(R.string.loc_a10f1671)
    val bip329ExportedMessage = stringResource(R.string.loc_c5473c1d)
    val bip329ImportedMessage = stringResource(R.string.loc_a70e9a3b)
    val feeBumpedMessage = stringResource(R.string.loc_a0665acf)
    val cpfpCreatedMessage = stringResource(R.string.loc_84d585b7)
    val transactionRedirectedMessage = stringResource(R.string.loc_331c24c8)
    var payjoinSuccessPopup by remember { mutableStateOf<WalletEvent.PayjoinSettled?>(null) }
    LaunchedEffect(appUnlockCounter, walletState.activeWallet?.id) {
        payjoinSuccessPopup = null
    }
    payjoinSuccessPopup?.let { settled ->
        PayjoinSendSuccessDialog(
            txid = settled.txid,
            recipientAddress = settled.recipientAddress,
            amountSats = settled.amountSats,
            senderFeeSats = settled.senderFeeSats,
            totalTxFeeSats = settled.totalTxFeeSats,
            usedFallback = settled.usedFallback,
            useSats = layer1Denomination == SecureStorage.DENOMINATION_SATS,
            privacyMode = privacyMode,
            onDismiss = {
                payjoinSuccessPopup = null
                viewModel.dismissPayjoinSession(PayjoinRole.SENDER)
            },
        )
    }
    val liquidOperationFailedMessage = stringResource(R.string.liquid_operation_failed)
    val liquidTransactionSentMessage = stringResource(R.string.loc_38a633d4)
    val swapCompletedTitle = stringResource(R.string.loc_932fd4d9)
    val swapCompletedBody = stringResource(R.string.loc_1b2f100c)
    val layer1ReceiveNotificationTitle = stringResource(R.string.loc_a11d4b84)
    val receiveNotificationBody = stringResource(R.string.loc_0ab66fae)
    val layer2ReceiveNotificationTitle = stringResource(R.string.loc_7cf79a48)
    val sparkPaymentReceivedTitle = stringResource(R.string.loc_739b859d)
    val sparkReceiveNotificationTitle = stringResource(R.string.spark_payment_received)
    val lnNodePaymentReceivedTitle = stringResource(R.string.loc_739b859d)
    val lnNodeReceiveNotificationTitle = stringResource(R.string.ln_node_payment_received)
    val arkPaymentReceivedTitle = stringResource(R.string.loc_739b859d)
    val arkReceiveNotificationTitle = stringResource(R.string.ark_title)
    val arkRefreshCompletedMessage = stringResource(R.string.ark_refresh_completed)
    val arkRefreshFailedFormat = stringResource(R.string.ark_refresh_failed_format)
    val arkMailboxRecoveryCompletedMessage = stringResource(R.string.ark_mailbox_recovery_completed)
    val arkMailboxRecoveryFailedFormat = stringResource(R.string.ark_mailbox_recovery_failed_format)
    val arkReceiveAddressInvalidMessage = stringResource(R.string.ark_receive_address_invalid)
    val arkDbExportDoneMessage = stringResource(R.string.ark_db_export_done)
    val arkDbImportDoneMessage = stringResource(R.string.ark_db_import_done)
    val arkDbTransferFailedFormat = stringResource(R.string.ark_db_transfer_failed_format)
    val arkDbAutoBackupFailedFormat = stringResource(R.string.ark_db_auto_backup_failed_format)
    val arkEsploraFallbackFormat = stringResource(R.string.ark_esplora_fallback_format)
    val arkBoardSuccessFormat = stringResource(R.string.ark_board_success_format)
    val arkBoardFailedGenericMessage = stringResource(R.string.ark_board_failed_generic)
    val arkBoardNoFallbackMessage = stringResource(R.string.ark_board_no_fallback_address)
    val arkBoardBroadcastMismatchMessage = stringResource(R.string.ark_board_broadcast_mismatch)
    val arkRecoverOnchainNeedL1AddressMessage = stringResource(R.string.ark_recover_onchain_need_l1_address)
    val arkRecoverOnchainClearedMessage = stringResource(R.string.ark_recover_onchain_cleared)
    val arkRecoverOnchainSuccessFormat = stringResource(R.string.ark_recover_onchain_success_format)
    val arkRecoverOnchainFailedFormat = stringResource(R.string.ark_recover_onchain_failed_format)
    val arkErrorGenericMessage = stringResource(R.string.ark_error_generic)

    val arkExitPlanSavedMessage = stringResource(R.string.ark_exit_presign_saved)
    val arkExitPlanSaveFailedMessage = stringResource(R.string.ark_exit_presign_save_failed)
    val sparkWithdrawalFailedMessage = stringResource(R.string.spark_transfer_withdrawal_failed)
    val sparkExitBackupSavedMessage = stringResource(R.string.spark_exit_backup_saved)
    val sparkExitInvalidDestinationMessage = stringResource(R.string.loc_04536bb4)
    val sparkDepositClaimDoneMessage = stringResource(R.string.spark_deposit_claim_done)
    val sparkDepositClaimSubmittedMessage = stringResource(R.string.spark_deposit_claim_submitted)
    val sparkDepositClaimDeferredMessage = stringResource(R.string.spark_deposit_claim_deferred)
    val sparkExitDoneMessage = stringResource(R.string.spark_exit_done)
    // Friendly Spark error mapping - curated validation messages pass through
    // verbatim; SDK/transport internals collapse to localized generics so raw
    // protocol text never reaches a snackbar.
    val sparkErrInsufficient = stringResource(R.string.loc_534e1eb2)
    val sparkErrUnavailable = stringResource(R.string.spark_error_unavailable)
    val sparkErrConnection = stringResource(R.string.spark_error_connection)
    val sparkErrGeneric = stringResource(R.string.spark_error_generic)
    val sparkExitErrorLocalizer =
        remember(sparkErrInsufficient, sparkErrUnavailable, sparkErrConnection, sparkErrGeneric) {
            object : SparkServiceErrors.Localizer {
                override fun get(resId: Int): String =
                    when (resId) {
                        R.string.loc_534e1eb2 -> sparkErrInsufficient
                        R.string.spark_error_unavailable -> sparkErrUnavailable
                        R.string.spark_error_connection -> sparkErrConnection
                        else -> sparkErrGeneric
                    }
            }
        }
    fun sparkErrorMessage(error: Exception): String =
        SparkServiceErrors.mapFailure(sparkExitErrorLocalizer, error, sparkWithdrawalFailedMessage)
    val suppressWalletServerSnackbar: (String) -> Boolean = { message ->
        message.startsWith(ServerConnectError.MESSAGE) ||
            message == "Not connected to Electrum server" ||
            message == "Connection timed out" ||
            message == "Connection lost" ||
            message == "Server connection lost" ||
            message == "Tor connection timed out" ||
            message.startsWith("Tor failed to start:") ||
            message.startsWith("Auto-switched to ") ||
            message == "Auto-switch failed - no reachable servers"
    }
    val suppressLiquidServerSnackbar: (String) -> Boolean = { message ->
        message.startsWith("Connection failed:") ||
            message == "Not connected to Electrum" ||
            message == "Tor connection timed out" ||
            message.startsWith("Tor failed to start:") ||
            message.startsWith("Switching Liquid server to ")
    }

    // Handle events - show notifications and navigate as needed
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is WalletEvent.Error -> {
                    if (!suppressWalletServerSnackbar(event.message)) {
                        snackbarHostState.showSnackbar(
                            event.message.ifBlank {
                                walletOperationFailedMessage
                            },
                        )
                    }
                }
                is WalletEvent.WalletImported -> {
                    liquidViewModel.reloadRestoredSettings()
                    sparkViewModel.reloadRestoredSettings()
                    arkViewModel.reloadRestoredSettings()
                    lightningNodeViewModel.reloadRestoredSettings()
                    Toast.makeText(context, walletAddedMessage, Toast.LENGTH_SHORT).show()
                    navController.navigate(Screen.Balance.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            inclusive = false
                        }
                        launchSingleTop = true
                    }
                }
                is WalletEvent.LightningNodeWalletCreated -> {
                    liquidViewModel.reloadRestoredSettings()
                    sparkViewModel.reloadRestoredSettings()
                    arkViewModel.reloadRestoredSettings()
                    lightningNodeViewModel.reloadRestoredSettings()
                    Toast.makeText(
                        context,
                        lightningNodeWalletAddedFormat.format(event.walletName),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                is WalletEvent.TransactionSent -> {
                    // The Send screen and the sweep tool show their own confirmation
                    // dialog; leaving those routes here would destroy it before the
                    // user sees the receipt.
                    val route = navController.currentDestination?.route
                    if (route != Screen.Send.route && route != Screen.SweepPrivateKey.route) {
                        Toast.makeText(
                            context,
                            transactionSentMessage,
                            Toast.LENGTH_SHORT,
                        ).show()
                        navController.navigate(Screen.Balance.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    }
                }
                is WalletEvent.PayjoinSettled -> {
                    payjoinSuccessPopup = event
                }
                is WalletEvent.PsbtCreated -> {
                    navController.navigate(Screen.PsbtExport.route)
                }
                is WalletEvent.WalletExported -> {
                    Toast.makeText(context, walletExportedMessage, Toast.LENGTH_SHORT).show()
                }
                is WalletEvent.Bip329LabelsExported -> {
                    Toast.makeText(context, bip329ExportedMessage, Toast.LENGTH_SHORT).show()
                }
                is WalletEvent.Bip329LabelsImported -> {
                    Toast.makeText(context, bip329ImportedMessage, Toast.LENGTH_SHORT).show()
                }
                is WalletEvent.FeeBumped -> {
                    Toast.makeText(context, feeBumpedMessage, Toast.LENGTH_SHORT).show()
                }
                is WalletEvent.CpfpCreated -> {
                    Toast.makeText(context, cpfpCreatedMessage, Toast.LENGTH_SHORT).show()
                }
                is WalletEvent.TransactionRedirected -> {
                    Toast.makeText(context, transactionRedirectedMessage, Toast.LENGTH_SHORT).show()
                }
                is WalletEvent.SyncCompleted,
                is WalletEvent.WalletSwitched,
                is WalletEvent.LabelsRestored,
                -> {
                    if (event is WalletEvent.LabelsRestored) {
                        liquidViewModel.refreshCachedWalletState()
                    }
                }
                // Other success events - no notification needed, UI updates reflect the change
                is WalletEvent.Connected,
                is WalletEvent.WalletDeleted,
                is WalletEvent.ServerDeleted,
                is WalletEvent.AddressGenerated,
                -> { }
            }
        }
    }

    LaunchedEffect(isLiquidAvailable) {
        liquidViewModel.setLiquidContextActive(isLiquidAvailable)
    }

    LaunchedEffect(isLiquidAvailable) {
        if (!isLiquidAvailable) return@LaunchedEffect
        liquidViewModel.events.collect { event ->
            when (event) {
                is LiquidEvent.Error -> {
                    if (!suppressLiquidServerSnackbar(event.message)) {
                        snackbarHostState.showSnackbar(liquidOperationFailedMessage)
                    }
                }
                is LiquidEvent.PsetCreated -> {
                    if (navController.currentDestination?.route != Screen.LiquidPsetExport.route) {
                        navController.navigate(Screen.LiquidPsetExport.route)
                    }
                }
                is LiquidEvent.TransactionSent -> {
                    liquidViewModel.clearSendDraft()
                    liquidViewModel.cancelPsetFlow()
                    if (navController.currentDestination?.route == Screen.LiquidPsetExport.route) {
                        navController.popBackStack()
                    }
                    Toast.makeText(context, liquidTransactionSentMessage, Toast.LENGTH_SHORT).show()
                }
                is LiquidEvent.SwapCompleted -> {
                    viewModel.sync()
                    postWalletNotification(
                        key = "swap-completed-${event.swapId}",
                        title = swapCompletedTitle,
                        body = swapCompletedBody,
                    )
                    Toast.makeText(context, swapCompletedTitle, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(isSparkAvailable) {
        if (!isSparkAvailable) return@LaunchedEffect
        sparkViewModel.events.collect { event ->
            when (event) {
                is SparkEvent.PaymentReceived -> {
                    postWalletNotification(
                        key = "spark-receive-${event.paymentId}",
                        title = sparkReceiveNotificationTitle,
                        body = receiveNotificationBody,
                    )
                    Toast.makeText(context, sparkPaymentReceivedTitle, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(isLightningAvailable) {
        if (!isLightningAvailable) return@LaunchedEffect
        lightningNodeViewModel.events.collect { event ->
            when (event) {
                is LightningNodeEvent.PaymentReceived -> {
                    postWalletNotification(
                        key = "ln-node-receive-${event.paymentId}",
                        title = lnNodeReceiveNotificationTitle,
                        body = receiveNotificationBody,
                    )
                    Toast.makeText(context, lnNodePaymentReceivedTitle, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    LaunchedEffect(isArkAvailable) {
        if (!isArkAvailable) return@LaunchedEffect
        arkViewModel.events.collect { event ->
            when (event) {
                is ArkEvent.PaymentReceived -> {
                    postWalletNotification(
                        key = "ark-receive-${event.movementId}",
                        title = arkReceiveNotificationTitle,
                        body = receiveNotificationBody,
                    )
                    Toast.makeText(context, arkPaymentReceivedTitle, Toast.LENGTH_SHORT).show()
                }
                is ArkEvent.NeedsRefresh,
                is ArkEvent.RefreshSoon,
                -> {
                    // Balance popup handles refresh urgency; keep snackbars for results only.
                }
                is ArkEvent.RefreshSubmitted -> {
                    // Auto delegated refresh is silent; manual / one-tap get a clear submit ack.
                    if (!event.automatic) {
                        val outputCount = event.vtxoCount.coerceAtLeast(1)
                        val msg =
                            event.scheduledHeight?.let {
                                resources.getQuantityString(
                                    R.plurals.ark_refresh_submitted_scheduled_snackbar,
                                    outputCount,
                                    outputCount,
                                    it,
                                )
                            } ?: resources.getQuantityString(
                                R.plurals.ark_refresh_submitted_snackbar,
                                outputCount,
                                outputCount,
                            )
                        snackbarHostState.showSnackbar(msg)
                    }
                }
                is ArkEvent.RefreshCompleted -> {
                    // Auto delegated refresh is silent; only surface manual / one-tap results.
                    if (!event.automatic) {
                        snackbarHostState.showSnackbar(arkRefreshCompletedMessage)
                    }
                }
                is ArkEvent.RefreshFailed -> {
                    if (!event.automatic) {
                        snackbarHostState.showSnackbar(
                            arkRefreshFailedFormat.format(event.message),
                        )
                    }
                }
                is ArkEvent.MailboxRecoveryCompleted -> {
                    snackbarHostState.showSnackbar(
                        event.detail ?: arkMailboxRecoveryCompletedMessage,
                    )
                }
                is ArkEvent.MailboxRecoveryFailed -> {
                    snackbarHostState.showSnackbar(
                        arkMailboxRecoveryFailedFormat.format(event.message),
                    )
                }
                is ArkEvent.MailboxRescanBlocked -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is ArkEvent.ForeignReceiveAddressRejected -> {
                    snackbarHostState.showSnackbar(arkReceiveAddressInvalidMessage)
                }
                is ArkEvent.ArkDbExported -> {
                    snackbarHostState.showSnackbar(arkDbExportDoneMessage)
                }
                is ArkEvent.ArkDbImported -> {
                    snackbarHostState.showSnackbar(arkDbImportDoneMessage)
                }
                is ArkEvent.ArkDbTransferFailed -> {
                    snackbarHostState.showSnackbar(
                        arkDbTransferFailedFormat.format(event.message),
                    )
                }
                is ArkEvent.ArkDbAutoBackupFailed -> {
                    snackbarHostState.showSnackbar(
                        arkDbAutoBackupFailedFormat.format(event.message),
                    )
                }
                is ArkEvent.ArkDbAutoBackedUp -> Unit
                is ArkEvent.EsploraFallbackUsed -> {
                    snackbarHostState.showSnackbar(
                        arkEsploraFallbackFormat.format(event.activeUrl),
                    )
                }
                is ArkEvent.OnchainUnavailable -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is ArkEvent.BoardSucceeded -> {
                    val amountLabel =
                        if (layer2Denomination == SecureStorage.DENOMINATION_SATS) {
                            formatAmount(event.amountSats.toULong(), useSats = true, includeUnit = true)
                        } else {
                            formatAmount(event.amountSats.toULong(), useSats = false, includeUnit = true)
                        }
                    snackbarHostState.showSnackbar(
                        arkBoardSuccessFormat.format(amountLabel),
                    )
                }
                is ArkEvent.BoardFailed -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is ArkEvent.RecoverSucceeded -> {
                    val detail = event.txid.trim()
                    snackbarHostState.showSnackbar(
                        if (detail.isBlank()) {
                            arkRecoverOnchainClearedMessage
                        } else {
                            val short =
                                if (detail.length > 16) {
                                    "${detail.take(8)}…${detail.takeLast(8)}"
                                } else {
                                    detail
                                }
                            arkRecoverOnchainSuccessFormat.format(short)
                        },
                    )
                    viewModel.sync()
                    arkViewModel.refresh()
                }
                is ArkEvent.RecoverFailed -> {
                    snackbarHostState.showSnackbar(
                        arkRecoverOnchainFailedFormat.format(
                            event.message.ifBlank { arkErrorGenericMessage },
                        ),
                    )
                }
                else -> Unit
            }
        }
    }

    LaunchedEffect(
        walletState.activeWallet?.id,
        walletState.transactions,
        walletState.isTransactionHistoryLoading,
        walletNotificationsEnabled,
        initialSyncComplete,
    ) {
        if (!initialSyncComplete) return@LaunchedEffect
        val walletId = walletState.activeWallet?.id ?: return@LaunchedEffect
        val currentTransactions = walletState.transactions
        delay(400.milliseconds)

        val persistedTxids = secureStorage.getNotifiedTxids(walletId)
        val currentTxids = currentTransactions.map { it.txid }.toSet()
        val hadBaseline = secureStorage.hasNotifiedTxidsBaseline(walletId)
        if (walletState.isTransactionHistoryLoading) {
            val merged = persistedTxids + currentTxids
            if (merged != persistedTxids || !hadBaseline) {
                secureStorage.saveNotifiedTxids(walletId, merged)
                secureStorage.setNotifiedTxidsBaseline(walletId, true)
            }
            return@LaunchedEffect
        }
        val trackingUpdate =
            WalletNotificationPolicy.updateTrackedTransactions(
                currentTxids = currentTxids,
                trackedTxids = persistedTxids,
                baselineEstablished = hadBaseline,
            )

        if (
            WalletNotificationPolicy.shouldPersistTracking(
                previousTrackedTxids = persistedTxids,
                previousBaselineEstablished = hadBaseline,
                update = trackingUpdate,
            )
        ) {
            secureStorage.saveNotifiedTxids(walletId, trackingUpdate.trackedTxids)
            secureStorage.setNotifiedTxidsBaseline(walletId, trackingUpdate.baselineEstablished)
        }

        if (!walletNotificationsEnabled || trackingUpdate.notifyTxids.isEmpty()) {
            return@LaunchedEffect
        }

        val newIncomingTransactions =
            currentTransactions.filter { tx ->
                tx.amountSats > 0 && tx.txid in trackingUpdate.notifyTxids
            }
        if (newIncomingTransactions.isEmpty()) return@LaunchedEffect

        newIncomingTransactions.forEach { tx ->
            postWalletNotification(
                key = "l1-receive-${walletId}-${tx.txid}",
                title = layer1ReceiveNotificationTitle,
                body = receiveNotificationBody,
            )
        }
    }

    LaunchedEffect(
        loadedLiquidWalletId,
        liquidState.transactions,
        walletNotificationsEnabled,
        initialLiquidSyncComplete,
    ) {
        if (!initialLiquidSyncComplete) return@LaunchedEffect
        val walletId = loadedLiquidWalletId ?: return@LaunchedEffect
        val currentTransactions = liquidState.transactions
        delay(400.milliseconds)

        val persistedTxids = secureStorage.getNotifiedLiquidTxids(walletId)
        val currentTxids = currentTransactions.map { it.txid }.toSet()
        val hadBaseline = secureStorage.hasNotifiedLiquidTxidsBaseline(walletId)
        val trackingUpdate =
            WalletNotificationPolicy.updateTrackedTransactions(
                currentTxids = currentTxids,
                trackedTxids = persistedTxids,
                baselineEstablished = hadBaseline,
            )

        if (
            WalletNotificationPolicy.shouldPersistTracking(
                previousTrackedTxids = persistedTxids,
                previousBaselineEstablished = hadBaseline,
                update = trackingUpdate,
            )
        ) {
            secureStorage.saveNotifiedLiquidTxids(walletId, trackingUpdate.trackedTxids)
            secureStorage.setNotifiedLiquidTxidsBaseline(walletId, trackingUpdate.baselineEstablished)
        }

        if (!walletNotificationsEnabled || trackingUpdate.notifyTxids.isEmpty()) {
            return@LaunchedEffect
        }

        val newIncomingTransactions =
            currentTransactions.filter { tx ->
                tx.balanceSatoshi > 0 &&
                    tx.type == github.aeonbtc.ibiswallet.data.model.LiquidTxType.RECEIVE &&
                    tx.source == LiquidTxSource.NATIVE &&
                    tx.txid in trackingUpdate.notifyTxids
            }
        if (newIncomingTransactions.isEmpty()) return@LaunchedEffect

        newIncomingTransactions.forEach { tx ->
            postWalletNotification(
                key = "l2-receive-${walletId}-${tx.txid}",
                title = layer2ReceiveNotificationTitle,
                body = receiveNotificationBody,
            )
        }
    }

    LaunchedEffect(
        liquidState.transactions,
        visibleSparkState.payments,
        visibleSparkState.unclaimedDeposits,
        visibleLightningState.payments,
        lightningOnchainState.transactions,
        visibleArkState.movements,
    ) {
        viewModel.setExternalHistoricalTxTimestamps(
            buildMap {
                liquidState.transactions.forEach { tx ->
                    put(tx.txid, tx.timestamp)
                }
                visibleSparkState.payments.forEach { payment ->
                    put(payment.id, payment.timestamp)
                }
                visibleSparkState.unclaimedDeposits.forEach { deposit ->
                    put(deposit.txid, deposit.timestamp)
                }
                visibleLightningState.payments.forEach { payment ->
                    put(payment.id, payment.timestamp)
                    payment.paymentHash?.takeIf { it.isNotBlank() }?.let { hash ->
                        put(hash, payment.timestamp)
                    }
                }
                lightningOnchainState.transactions.forEach { tx ->
                    put(tx.txid, tx.timestamp)
                }
                visibleArkState.movements.forEach { movement ->
                    val millis =
                        parseArkHistoricalTimestampMillis(movement.createdAt)
                            ?: parseArkHistoricalTimestampMillis(movement.completedAt.orEmpty())
                            ?: parseArkHistoricalTimestampMillis(movement.updatedAt)
                    put(movement.id.toString(), millis)
                }
            },
        )
    }

    LaunchedEffect(historicalTxFiatEnabled) {
        if (!historicalTxFiatEnabled) {
            showHistoricalTxPrices = false
        }
    }

    // ── Layer 2 (Liquid) wallet lifecycle ──
    // Load/unload the Liquid wallet when:
    // - The active Bitcoin wallet changes
    // - Layer 2 is enabled/disabled
    // - Per-wallet Liquid toggle changes
    LaunchedEffect(walletState.activeWallet?.id, isLayer2Enabled) {
        val activeWallet = walletState.activeWallet ?: return@LaunchedEffect
        val walletId = activeWallet.id

        if (!isLayer2Enabled) {
            liquidViewModel.unloadLiquidWallet()
            return@LaunchedEffect
        }

        if (!liquidViewModel.isLiquidEnabledForWallet(walletId)) {
            liquidViewModel.unloadLiquidWallet()
            return@LaunchedEffect
        }

        // Non-Liquid-watch-only wallets still require a mnemonic (BIP39 wallets only)
        if (activeWallet.isWatchOnly && !liquidViewModel.isLiquidWatchOnly(walletId)) {
            liquidViewModel.unloadLiquidWallet()
            return@LaunchedEffect
        }

        // Load (or initialize on first use) the Liquid wallet from cached state,
        // letting the repository fetch key material lazily if needed.
        liquidViewModel.loadLiquidWallet(walletId)
    }

    // Load persisted L1/L2 rail only on wallet switch - not on every L2 provider toggle
    // (that would clobber an intentional LAYER2 pin from the exclusive-enable path).
    LaunchedEffect(walletState.activeWallet?.id) {
        val walletId = walletState.activeWallet?.id ?: return@LaunchedEffect
        liquidViewModel.loadActiveLayer(walletId)
    }

    LaunchedEffect(walletState.activeWallet?.id, isSparkLayer2Enabled, activeLayer2Provider) {
        val activeWallet = walletState.activeWallet ?: return@LaunchedEffect
        val walletId = activeWallet.id

        if (!isSparkLayer2Enabled || activeLayer2Provider != Layer2Provider.SPARK) {
            sparkViewModel.unloadSparkWallet()
            return@LaunchedEffect
        }

        sparkViewModel.loadSparkWallet(walletId)
    }

    LaunchedEffect(
        walletState.activeWallet?.id,
        isArkLayer2Enabled,
        activeLayer2Provider,
        arkEnabledWallets[walletState.activeWallet?.id],
    ) {
        val activeWallet = walletState.activeWallet ?: return@LaunchedEffect
        val walletId = activeWallet.id
        val arkOnForWallet =
            arkEnabledWallets[walletId] ?: arkViewModel.isArkEnabledForWallet(walletId)

        if (!isArkLayer2Enabled || activeLayer2Provider != Layer2Provider.ARK || !arkOnForWallet) {
            // Unconditional - only the selected wallet may stay loaded. A stale session from a
            // previously selected wallet must die even though loaded != walletId.
            arkViewModel.unloadArkWallet()
            return@LaunchedEffect
        }

        arkViewModel.loadArkWallet(walletId)
    }

    LaunchedEffect(walletState.activeWallet?.id, isLightningNodeLayer2Enabled, activeLayer2Provider) {
        val activeWallet = walletState.activeWallet
        if (
            activeWallet == null ||
            !isLightningNodeLayer2Enabled ||
            activeLayer2Provider != Layer2Provider.LIGHTNING
        ) {
            lightningNodeViewModel.unloadLightningWallet()
            return@LaunchedEffect
        }

        lightningNodeViewModel.loadLightningWallet(activeWallet.id)
    }

    LaunchedEffect(activeWalletObj?.id, isLiquidAvailable, isActiveWalletLiquidWatchOnly, activeLayer) {
        val walletId = activeWalletObj?.id ?: return@LaunchedEffect
        if (isLiquidAvailable && isActiveWalletLiquidWatchOnly && activeLayer != WalletLayer.LAYER2) {
            liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
        }
    }

    // On selecting an NWC wallet, start on Layer 2 once. Pills stay fully usable.
    LaunchedEffect(activeWalletObj?.id) {
        val walletId = activeWalletObj?.id ?: return@LaunchedEffect
        if (!isLightningAvailable) return@LaunchedEffect
        val type = lightningNodeViewModel.getConfig(walletId).type
        if (type == github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType.NWC) {
            liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
        }
    }

    // The Layer 2 center rail (Swap / transfer / Channels) is a single provider-agnostic
    // destination. A provider switch re-renders the open route in place; the only navigation
    // left here is leaving the center rail when no Layer 2 remains.
    fun isLayer2CenterRoute(route: String?): Boolean =
        route == Screen.Layer2Center.route ||
            route == Screen.Swap.route ||
            route == Screen.SparkTransfer.route ||
            route == Screen.ArkTransfer.route ||
            route == Screen.LightningNodeChannels.route

    fun resolveActiveLayer2ProviderNow(): Layer2Provider {
        val wallet = walletState.activeWallet ?: return Layer2Provider.NONE
        val walletId = wallet.id
        return resolveActiveLayer2Provider(
            walletId = walletId,
            arkEnabled = arkViewModel.isArkEnabledForWallet(walletId),
            arkGlobalEnabled = secureStorage.isArkLayer2Enabled(),
            arkEligible = arkViewModel.isEligible(walletId),
            lightningEnabled = lightningNodeViewModel.isLightningNodeEnabledForWallet(walletId),
            lightningGlobalEnabled = secureStorage.isLightningNodeLayer2Enabled(),
            sparkEnabled = sparkViewModel.isSparkEnabledForWallet(walletId),
            sparkGlobalEnabled = secureStorage.isSparkLayer2Enabled(),
            liquidEnabled = liquidViewModel.isLiquidEnabledForWallet(walletId),
            liquidGlobalEnabled = secureStorage.isLayer2Enabled(),
            liquidWatchOnly = liquidViewModel.isLiquidWatchOnly(walletId),
            isWatchOnly = wallet.isWatchOnly,
            isBip39Seed = wallet.seedFormat == github.aeonbtc.ibiswallet.data.model.SeedFormat.BIP39,
        )
    }

    LaunchedEffect(activeLayer2Provider, currentDestination?.route, isLayer2Available) {
        val route = currentDestination?.route ?: return@LaunchedEffect
        if (!isLayer2CenterRoute(route)) return@LaunchedEffect

        var provider = activeLayer2Provider
        if (provider == Layer2Provider.NONE) {
            // Exclusive disable→enable races through NONE briefly; re-sample after settle.
            delay(150.milliseconds)
            provider = resolveActiveLayer2ProviderNow()
            // The provider changed while settling: this effect instance is stale (its
            // captured availability predates the change). Bail out - the fresh effect
            // launched by the key change decides with current values (F4).
            if (provider != activeLayer2Provider) return@LaunchedEffect
        }
        if (provider == Layer2Provider.NONE || !isLayer2Available) {
            navController.navigate(Screen.Balance.route) {
                popUpTo(route) { inclusive = true }
                launchSingleTop = true
            }
            return@LaunchedEffect
        }

        // Keep the L2 rail selected. The open center route renders the active provider itself.
        walletState.activeWallet?.id?.let { walletId ->
            liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
        }
    }

    val activeMainWalletId = walletState.activeWallet?.id
    val isPendingLayerReady =
        when (pendingMainLayer) {
            WalletLayer.LAYER1 -> activeLayer == WalletLayer.LAYER1
            WalletLayer.LAYER2 ->
                if (!isLayer2Available) {
                    true
                } else if (isLightningAvailable) {
                    activeLayer == WalletLayer.LAYER2 &&
                        loadedLightningWalletId == pendingMainWalletId &&
                        (lightningNodeState.isInitialized || lightningNodeState.error != null)
                } else if (isSparkAvailable) {
                    activeLayer == WalletLayer.LAYER2 &&
                        loadedSparkWalletId == pendingMainWalletId &&
                        (sparkState.isInitialized || sparkState.error != null)
                } else if (isArkAvailable) {
                    // Native Bark open + mailbox recovery can take tens of seconds.
                    // Cache paints during connect - do not hold AppLaunchLoadingScreen on it.
                    activeMainWalletId == pendingMainWalletId
                } else {
                    activeLayer == WalletLayer.LAYER2 &&
                        loadedLiquidWalletId == pendingMainWalletId &&
                        (liquidState.isInitialized || liquidState.error != null)
                }
        }
    val shouldBlockMainContent =
        pendingMainWalletId != null &&
            uiState.error == null &&
            (
                activeMainWalletId != pendingMainWalletId ||
                    (
                        !hasCompletedInitialMainLoad ||
                            pendingMainLayer != WalletLayer.LAYER2
                    ) &&
                    !isPendingLayerReady
            )

    LaunchedEffect(pendingMainWalletId, shouldBlockMainContent) {
        if (pendingMainWalletId != null && !shouldBlockMainContent) {
            pendingMainWalletId = null
        }
    }

    LaunchedEffect(shouldBlockMainContent) {
        if (!shouldBlockMainContent) {
            hasCompletedInitialMainLoad = true
        }
    }

    if (shouldBlockMainContent && !hasCompletedInitialMainLoad) {
        AppLaunchLoadingScreen()
        return
    }

    val isElectrumTorBootstrapping =
        uiState.isConnecting &&
            electrumConfig?.isOnionAddress() == true &&
            torState.status != TorStatus.CONNECTED
    val isLiquidTorBootstrapping =
        showLiquidConnecting &&
            liquidElectrumConfig?.isOnionAddress() == true &&
            liquidTorState.status != TorStatus.CONNECTED
    val electrumStatusColor =
        when {
            isElectrumTorBootstrapping -> TorPurple
            uiState.isConnecting -> BitcoinOrange
            uiState.isConnected -> SuccessGreen
            uiState.error != null -> ErrorRed
            else -> TextSecondary
        }
    val liquidStatusColor =
        when {
            isLiquidTorBootstrapping -> TorPurple
            showLiquidConnecting -> BitcoinOrange
            isLiquidConnected -> SuccessGreen
            liquidConnectionError != null -> ErrorRed
            else -> TextSecondary
        }
    val arkStatusColor =
        when {
            visibleArkConnecting -> BitcoinOrange
            visibleArkConnected -> SuccessGreen
            visibleArkState.error != null -> ErrorRed
            else -> TextSecondary
        }
    val layer2StatusColor =
        when {
            isLightningAvailable ->
                when {
                    visibleLightningConnecting -> BitcoinOrange
                    visibleLightningConnected -> SuccessGreen
                    visibleLightningState.error != null -> ErrorRed
                    else -> TextSecondary
                }
            isSparkAvailable ->
                when {
                    visibleSparkConnecting -> BitcoinOrange
                    visibleSparkConnected -> SuccessGreen
                    else -> TextSecondary
                }
            isArkAvailable -> arkStatusColor
            else -> liquidStatusColor
        }
    val headerStatusChromeColor =
        when {
            isLiquidAvailable && uiState.isConnected && isLiquidConnected -> SuccessGreen
            isLiquidAvailable && (showLiquidConnecting || uiState.isConnecting) -> BitcoinOrange
            isLiquidAvailable && (uiState.isConnected || isLiquidConnected) -> SuccessGreen
            // Lightning Node wallets do not use Electrum - chrome follows LN only.
            isLightningAvailable && visibleLightningConnecting -> BitcoinOrange
            isLightningAvailable && visibleLightningConnected -> SuccessGreen
            isLightningAvailable && visibleLightningState.error != null -> ErrorRed
            isLightningAvailable && !visibleLightningConnected -> TextSecondary
            isSparkAvailable && (visibleSparkConnecting || uiState.isConnecting) -> BitcoinOrange
            isSparkAvailable && uiState.isConnected && visibleSparkConnected -> SuccessGreen
            isSparkAvailable && (uiState.isConnecting || !visibleSparkConnected) -> TextSecondary
            isArkAvailable && (visibleArkConnecting || uiState.isConnecting) -> BitcoinOrange
            isArkAvailable && uiState.isConnected && visibleArkConnected -> SuccessGreen
            isArkAvailable && visibleArkState.error != null -> ErrorRed
            isArkAvailable && (uiState.isConnecting || !visibleArkConnected) -> TextSecondary
            uiState.isConnecting -> BitcoinOrange
            else -> electrumStatusColor
        }


    @Composable
    fun ArkConnectionCard(
        onOpenSettings: () -> Unit,
        onConnect: () -> Unit,
        onDisconnect: () -> Unit,
        onCancelConnection: () -> Unit,
    ) {
        val isConnected = visibleArkConnected
        val isConnecting = visibleArkConnecting
        val statusColor =
            when {
                isConnecting -> BitcoinOrange
                isConnected -> SuccessGreen
                visibleArkState.error != null -> ErrorRed
                else -> TextSecondary
            }
        val borderColor =
            when {
                isConnected -> SuccessGreen
                isConnecting -> BitcoinOrange
                visibleArkState.error != null -> ErrorRed
                else -> BorderColor
            }

        val serverUrl =
            visibleArkState.serverAddress?.takeIf { it.isNotBlank() }
                ?: arkViewModel.getArkServerAddress()
        val esploraUrl = arkEsploraAddress
        val fingerprint = visibleArkState.fingerprint?.takeIf { it.isNotBlank() }
        val serverName = stringResource(R.string.ark_connection_server_name)
        // Each endpoint states its own transport: Bark dials the ASP directly (no Tor path),
        // Esplora follows whichever host the user configured. SSL/TCP comes from the scheme,
        // the Tor badge only appears for an onion endpoint.
        val aspIsOnion = isOnionHostUrl(serverUrl)
        val esploraIsOnion = isOnionHostUrl(esploraUrl)
        val aspUsesSsl = usesSslScheme(serverUrl, aspIsOnion)
        val esploraUsesSsl = usesSslScheme(esploraUrl, esploraIsOnion)

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCard),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dns,
                            contentDescription = null,
                            tint = ArkRust,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ark_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        HeaderSettingsCog(onClick = onOpenSettings)
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val canConnect = activeWalletObj != null && !isConnected && !isConnecting
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(
                                        width = 1.dp,
                                        color = if (canConnect) BorderColor else statusColor,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .background(
                                        if (canConnect) {
                                            DarkBackground
                                        } else {
                                            statusColor.copy(alpha = 0.15f)
                                        },
                                    )
                                    .then(
                                        if (canConnect) {
                                            Modifier.clickable(onClick = onConnect)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        color = statusColor,
                                        strokeWidth = 1.5.dp,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text =
                                        when {
                                            isConnecting -> stringResource(R.string.loc_066df953)
                                            isConnected -> stringResource(R.string.loc_98469a16)
                                            else -> stringResource(R.string.loc_bb72c083)
                                        },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor,
                                )
                            }
                        }

                        if (isConnected || isConnecting) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(1.dp, ErrorRed, RoundedCornerShape(6.dp))
                                        .background(ErrorRed)
                                        .clickable(
                                            onClick =
                                                if (isConnecting) {
                                                    onCancelConnection
                                                } else {
                                                    onDisconnect
                                                },
                                        ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription =
                                        if (isConnecting) {
                                            stringResource(R.string.loc_51bac044)
                                        } else {
                                            stringResource(R.string.loc_4f674841)
                                        },
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onError,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    isConnected -> SuccessGreen.copy(alpha = 0.08f)
                                    isConnecting -> BitcoinOrange.copy(alpha = 0.08f)
                                    visibleArkState.error != null -> ErrorRed.copy(alpha = 0.08f)
                                    else -> DarkSurfaceVariant
                                },
                            )
                            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.loc_3cf29f70),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.width(72.dp),
                        )
                        Text(
                            text = serverName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                        label = stringResource(R.string.ark_connection_server_label) + ":",
                        value = serverUrl,
                        trailing = {
                            github.aeonbtc.ibiswallet.ui.screens.TransportBadge(
                                useSsl = aspUsesSsl,
                                onion = aspIsOnion,
                            )
                        },
                    )
                    github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                        label = stringResource(R.string.ark_connection_esplora_label) + ":",
                        value = esploraUrl,
                        trailing = {
                            github.aeonbtc.ibiswallet.ui.screens.TransportBadge(
                                useSsl = esploraUsesSsl,
                                onion = esploraIsOnion,
                                torConnecting = isConnecting || !isConnected,
                            )
                        },
                    )
                    if (isConnected) {
                        fingerprint?.let { fp ->
                            github.aeonbtc.ibiswallet.ui.screens.ServerDetailRow(
                                label = stringResource(R.string.spark_connection_identity_label) + ":",
                                value = fp,
                                monospace = true,
                                fullValue = true,
                            )
                        }
                    }
                }

                val err = visibleArkState.error
                if (err != null && !isConnecting) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
            }
        }
    }

    if (showServerStatusDialog) {
        Dialog(
            onDismissRequest = { showServerStatusDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                shape = RoundedCornerShape(12.dp),
                color = DarkSurface,
                border = BorderStroke(1.dp, BorderColor),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = stringResource(R.string.server_status_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Lightning Node wallets use the node for L1 - no Electrum Bitcoin card.
                    if (!isLightningAvailable) {
                        CurrentServerCard(
                            server = electrumConfig,
                            isConnecting = uiState.isConnecting,
                            isConnected = uiState.isConnected,
                            error = uiState.error,
                            serverVersion = uiState.serverVersion,
                            blockHeight = walletState.blockHeight,
                            torState = torState,
                            isOnionServer = electrumConfig?.isOnionAddress() == true,
                            headerTitle = stringResource(R.string.loc_197cebf2),
                            headerTrailingContent = {
                                HeaderSettingsCog(
                                    onClick = {
                                        showServerStatusDialog = false
                                        navController.navigate(Screen.ElectrumConfig.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            },
                            onServerDetailsClick = {
                                showServerStatusDialog = false
                                navController.navigate(Screen.ElectrumConfig.route) {
                                    launchSingleTop = true
                                }
                            },
                            onConnect = { serversState.activeServerId?.let(viewModel::connectToServer) },
                            onDisconnect = { viewModel.disconnect() },
                            onCancelConnection = { viewModel.cancelConnection() },
                            onAddServer = {
                                showServerStatusDialog = false
                                navController.navigate(Screen.ElectrumConfig.route) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    if (isLiquidAvailable) {
                        if (!isLightningAvailable) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        LiquidCurrentServerCard(
                            server = liquidElectrumConfig,
                            isConnecting = showLiquidConnecting,
                            isConnected = isLiquidConnected,
                            error = liquidConnectionError,
                            blockHeight = liquidBlockHeight,
                            torState = liquidTorState,
                            isOnionServer = liquidElectrumConfig?.isOnionAddress() == true,
                            headerTitle = stringResource(R.string.loc_22236665),
                            headerTrailingContent = {
                                HeaderSettingsCog(
                                    onClick = {
                                        showServerStatusDialog = false
                                        navController.navigate(Screen.LiquidServerConfig.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            },
                            onServerDetailsClick = {
                                showServerStatusDialog = false
                                navController.navigate(Screen.LiquidServerConfig.route) {
                                    launchSingleTop = true
                                }
                            },
                            onConnect = { liquidServersState.activeServerId?.let(liquidViewModel::connectToLiquidServer) },
                            onDisconnect = { liquidViewModel.disconnectLiquidServer() },
                            onCancelConnection = { liquidViewModel.cancelLiquidConnection() },
                            onAddServer = {
                                showServerStatusDialog = false
                                navController.navigate(Screen.LiquidServerConfig.route) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    if (isSparkAvailable) {
                        if (!isLightningAvailable || isLiquidAvailable) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        SparkConnectionCard(
                            sparkState = visibleSparkState,
                            walletName = activeWalletObj?.name,
                            hasActiveWallet = activeWalletObj != null,
                            isConnected = visibleSparkConnected,
                            isConnecting = visibleSparkConnecting,
                            onOpenSettings = {
                                showServerStatusDialog = false
                                navController.navigate(Screen.Layer2Options.route) {
                                    launchSingleTop = true
                                }
                            },
                            onConnect = {
                                activeWalletObj?.id?.let { walletId ->
                                    sparkViewModel.loadSparkWallet(walletId)
                                }
                            },
                            onDisconnect = {
                                sparkViewModel.unloadSparkWallet()
                            },
                            onCancelConnection = {
                                sparkViewModel.unloadSparkWallet()
                            },
                        )
                    }

                    if (isArkAvailable) {
                        if (!isLightningAvailable || isLiquidAvailable || isSparkAvailable) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        ArkConnectionCard(
                            onOpenSettings = {
                                showServerStatusDialog = false
                                navController.navigate(Screen.Layer2Options.route) {
                                    launchSingleTop = true
                                }
                            },
                            onConnect = {
                                activeWalletObj?.id?.let { walletId ->
                                    arkViewModel.loadArkWallet(walletId)
                                }
                            },
                            onDisconnect = {
                                arkViewModel.unloadArkWallet()
                            },
                            onCancelConnection = {
                                arkViewModel.unloadArkWallet()
                            },
                        )
                    }

                    if (isLightningAvailable) {
                        // Lightning-only wallet - LN card is first/only rail card.
                        if (isLiquidAvailable || isSparkAvailable || isArkAvailable) {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        LightningNodeConnectionStatusCard(
                            state = visibleLightningState,
                            walletName = activeWalletObj?.name,
                            isConnected = visibleLightningConnected,
                            isConnecting = visibleLightningConnecting,
                            onOpenSettings = {
                                showServerStatusDialog = false
                                val editId = activeWalletObj?.id
                                navController.navigate(
                                    Screen.LightningNodeConnection.createRoute(editId),
                                ) {
                                    launchSingleTop = true
                                }
                            },
                            onConnect = {
                                activeWalletObj?.id?.let { walletId ->
                                    lightningNodeViewModel.loadLightningWallet(walletId)
                                }
                            },
                            onDisconnect = {
                                lightningNodeViewModel.disconnectLightningWallet()
                            },
                            onCancelConnection = {
                                lightningNodeViewModel.disconnectLightningWallet()
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = BorderColor)
                    Spacer(modifier = Modifier.height(8.dp))
                    IbisButton(
                        onClick = { showServerStatusDialog = false },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.loc_d2c0aec0))
                    }
                }
            }
        }
    }

    @Composable
    fun ServerConfigRoute(initialSection: ServerConfigSection) {
        val activeLiquidServer = liquidServersState.servers.find { it.id == liquidServersState.activeServerId }

        CombinedServerConfigScreen(
            onBack = { navController.popBackStack() },
            initialSection = initialSection,
            // Global Layer 2 Liquid setting - not per-wallet Liquid enable.
            showLiquidSection = isLayer2Enabled,
            bitcoinContent = { contentModifier ->
                ElectrumConfigScreen(
                    modifier = contentModifier,
                    onBack = { navController.popBackStack() },
                    showHeader = false,
                    isConnecting = uiState.isConnecting,
                    isConnected = uiState.isConnected,
                    error = uiState.error,
                    savedServers = serversState.servers,
                    activeServerId = serversState.activeServerId,
                    onSaveServer = { config -> viewModel.saveServer(config) },
                    onDeleteServer = { serverId -> viewModel.deleteServer(serverId) },
                    onConnectToServer = { serverId -> viewModel.connectToServer(serverId) },
                    onTestServer = { config -> viewModel.testElectrumServer(config) },
                    onDisconnect = { viewModel.disconnect() },
                    onCancelConnection = { viewModel.cancelConnection() },
                    autoSwitchServer = autoSwitchServer,
                    onAutoSwitchServerChange = { enabled -> viewModel.setAutoSwitchServer(enabled) },
                    onReorderServers = { orderedIds -> viewModel.reorderServers(orderedIds) },
                    torState = torState,
                    isTorEnabled = viewModel.isTorEnabled(),
                    isActiveServerOnion = serversState.servers
                        .find { it.id == serversState.activeServerId }
                        ?.isOnionAddress() == true,
                    serverVersion = uiState.serverVersion,
                    blockHeight = walletState.blockHeight,
                )
            },
            liquidContent = { contentModifier ->
                LiquidServerConfigScreen(
                    modifier = contentModifier,
                    onBack = { navController.popBackStack() },
                    showHeader = false,
                    isConnecting = showLiquidConnecting,
                    isConnected = isLiquidConnected,
                    error = liquidConnectionError,
                    blockHeight = liquidBlockHeight,
                    savedServers = liquidServersState.servers,
                    activeServerId = liquidServersState.activeServerId,
                    onSaveServer = { config -> liquidViewModel.saveLiquidServer(config) },
                    onDeleteServer = { id -> liquidViewModel.removeLiquidServer(id) },
                    onConnectToServer = { id -> liquidViewModel.connectToLiquidServer(id) },
                    onTestServer = { config -> liquidViewModel.testLiquidServer(config) },
                    torState = liquidTorState,
                    isTorEnabled = isLiquidTorEnabled,
                    isActiveServerOnion = activeLiquidServer?.isOnionAddress() == true,
                    onDisconnect = { liquidViewModel.disconnectLiquidServer() },
                    onCancelConnection = { liquidViewModel.cancelLiquidConnection() },
                    autoSwitchServer = liquidAutoSwitch,
                    onAutoSwitchServerChange = { liquidViewModel.setLiquidAutoSwitchServer(it) },
                    onReorderServers = { orderedIds -> liquidViewModel.reorderLiquidServers(orderedIds) },
                )
            },
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(
                onItemClick = { item ->
                    scope.launch {
                        drawerState.close()
                    }
                    when (item) {
                        DrawerItem.ManageWallets -> {
                            navController.navigate(Screen.ManageWallets.route)
                        }
                        DrawerItem.ElectrumServer -> {
                            navController.navigate(Screen.ElectrumConfig.route)
                        }
                        DrawerItem.Settings -> {
                            navController.navigate(Screen.Settings.route)
                        }
                        DrawerItem.Layer2Options -> {
                            navController.navigate(Screen.Layer2Options.route)
                        }
                        DrawerItem.Security -> {
                            navController.navigate(Screen.Security.route)
                        }
                        DrawerItem.BackupRestore -> {
                            navController.navigate(Screen.BackupRestore.route)
                        }
                        DrawerItem.Tools -> {
                            navController.navigate(Screen.Tools.route)
                        }
                        DrawerItem.About -> {
                            navController.navigate(Screen.About.route)
                        }
                    }
                },
                appUpdateStatus = appUpdateStatus,
                onDownloadUpdateClick = { releaseUrl ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, releaseUrl.toUri()))
                    }
                },
                updateCheckEnabled = appUpdateCheckEnabled,
                onUpdateCheckEnabledChange = ::updateAppUpdateCheckEnabled,
            )
        },
        // Opening is handled by the leftmost-screen swipe above. Enabling the built-in
        // gesture only while the drawer is open preserves swipe-to-close.
        gesturesEnabled = drawerState.isOpen,
    ) {
        Scaffold(
            containerColor = DarkBackground,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (isMainScreen || isSubScreenWithTopBar) {
                    TopAppBar(
                        expandedHeight = if (isMainScreen) 40.dp else TopAppBarDefaults.TopAppBarExpandedHeight,
                        title = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isMainScreen && isSecurityEnabled) {
                                    IconButton(
                                        onClick = onLockApp,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = stringResource(R.string.loc_9071098c),
                                            tint = BitcoinOrange,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                if (isSubScreenWithTopBar) {
                                    Text(
                                        text = subScreenTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                } else {
                                    WalletSelectorDropdown(
                                        activeWallet = walletState.activeWallet,
                                        expanded = walletSelectorExpanded,
                                        onToggle = { walletSelectorExpanded = !walletSelectorExpanded },
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            if (isSubScreenWithTopBar) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.loc_cdfc6e09),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = {
                                                scope.launch {
                                                    drawerState.open()
                                                }
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = stringResource(R.string.loc_dd3795ad),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isMainScreen) {
                                Row(
                                    modifier =
                                        Modifier
                                            .padding(end = 8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(
                                                width = 1.dp,
                                                color = headerStatusChromeColor,
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            .background(headerStatusChromeColor.copy(alpha = 0.15f))
                                            .clickable(onClick = { showServerStatusDialog = true })
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isLayer2Available) {
                                        if (isLightningAvailable) {
                                            // Lightning Node - L1 is also the node - no Electrum Bitcoin half.
                                            if (visibleLightningConnecting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(8.dp),
                                                    color = layer2StatusColor,
                                                    strokeWidth = 1.5.dp,
                                                )
                                            } else {
                                                StatusDot(color = layer2StatusColor)
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text =
                                                    when {
                                                        visibleLightningConnecting ->
                                                            stringResource(R.string.loc_066df953)
                                                        else ->
                                                            stringResource(R.string.ln_node_pill_label)
                                                    },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = layer2StatusColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                        } else {
                                            // Electrum Bitcoin + L2 provider (Liquid / Spark)
                                            if (uiState.isConnecting) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(8.dp),
                                                    color = electrumStatusColor,
                                                    strokeWidth = 1.5.dp,
                                                )
                                            } else {
                                                StatusDot(color = electrumStatusColor)
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text =
                                                    when {
                                                        isElectrumTorBootstrapping -> stringResource(R.string.loc_268af6fe)
                                                        uiState.isConnecting -> stringResource(R.string.loc_066df953)
                                                        uiState.isConnected -> stringResource(R.string.loc_197cebf2)
                                                        else -> stringResource(R.string.loc_197cebf2)
                                                    },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = electrumStatusColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "|",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextSecondary,
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            if (
                                                (isLiquidAvailable && showLiquidConnecting) ||
                                                (isSparkAvailable && visibleSparkConnecting) ||
                                                (isArkAvailable && visibleArkConnecting)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(8.dp),
                                                    color = layer2StatusColor,
                                                    strokeWidth = 1.5.dp,
                                                )
                                            } else {
                                                StatusDot(color = layer2StatusColor)
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text =
                                                    when {
                                                        isSparkAvailable ->
                                                            when {
                                                                visibleSparkConnecting ->
                                                                    stringResource(R.string.loc_066df953)
                                                                else ->
                                                                    stringResource(R.string.loc_85f5955f)
                                                            }
                                                        isArkAvailable ->
                                                            when {
                                                                visibleArkConnecting ->
                                                                    stringResource(R.string.loc_066df953)
                                                                else ->
                                                                    stringResource(R.string.ark_title)
                                                            }
                                                        isLiquidTorBootstrapping ->
                                                            stringResource(R.string.loc_268af6fe)
                                                        showLiquidConnecting ->
                                                            stringResource(R.string.loc_066df953)
                                                        else -> stringResource(R.string.loc_22236665)
                                                    },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = layer2StatusColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                softWrap = false,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                        }
                                    } else {
                                        if (uiState.isConnecting) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(8.dp),
                                                color = electrumStatusColor,
                                                strokeWidth = 1.5.dp,
                                            )
                                        } else {
                                            StatusDot(color = electrumStatusColor)
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text =
                                                when {
                                                    isElectrumTorBootstrapping -> electrumStatusTorBootstrapping
                                                    uiState.isConnecting -> electrumStatusConnecting
                                                    uiState.isConnected -> electrumStatusConnected
                                                    else -> electrumStatusDisconnected
                                                },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = electrumStatusColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                    }
                                }
                            }
                        },
                        colors =
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = DarkBackground,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                            ),
                    )
                }
            },
            bottomBar = {
                if (!isPinSetupActive) {
                    NavigationBar(
                        containerColor = DarkSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        bottomNavItems.forEach { item ->
                            val itemTitle = stringResource(item.titleRes)
                            val selected =
                                currentDestination?.hierarchy?.any {
                                    it.route == item.screen.route
                                } == true

                            NavigationBarItem(
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = itemTitle,
                                        modifier = Modifier.size(26.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = itemTitle,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                    )
                                },
                                selected = selected,
                                onClick = {
                                    // Only navigate if not already on this screen
                                    if (currentDestination?.route != item.screen.route) {
                                        navController.navigate(item.screen.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                inclusive = false
                                            }
                                        }
                                    }
                                },
                                colors = run {
                                    val accent = if (isLayer2Available && activeLayer == WalletLayer.LAYER2) layer2Accent else BitcoinOrange
                                    NavigationBarItemDefaults.colors(
                                        selectedIconColor = accent,
                                        selectedTextColor = accent,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary,
                                        indicatorColor = Color.Transparent,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            var scrimAlpha by remember { mutableFloatStateOf(0f) }
            var transitioning by remember { mutableStateOf(false) }
            var suppressNavTransition by remember { mutableStateOf(false) }
            var pendingSwipe by remember { mutableStateOf<PendingSwipe?>(null) }

            // Advance only on drawn frames and cap each step. If the next screen blocks the UI
            // thread while composing, a wall-clock animation can finish before a single frame is
            // visible; this cannot skip ahead.
            suspend fun fadeScrimTo(target: Float, durationMs: Float) {
                val start = scrimAlpha
                if (start == target) return
                var elapsedMs = 0f
                var lastFrameNs = withFrameNanos { it }
                while (elapsedMs < durationMs) {
                    val frameNs = withFrameNanos { it }
                    elapsedMs += ((frameNs - lastFrameNs) / 1_000_000f).coerceIn(0f, 20f)
                    lastFrameNs = frameNs
                    val fraction = (elapsedMs / durationMs).coerceIn(0f, 1f)
                    scrimAlpha =
                        start + (target - start) * FastOutSlowInEasing.transform(fraction)
                }
                scrimAlpha = target
            }

            LaunchedEffect(pendingSwipe) {
                val swipe = pendingSwipe ?: return@LaunchedEffect
                val action = swipe.action
                val changesRoute =
                    action is SwipeAction.NavigateTab ||
                        (action is SwipeAction.SwitchLayer && action.exitTransferRoute != null)
                if (changesRoute) suppressNavTransition = true

                when (action) {
                    is SwipeAction.NavigateTab -> {
                        navController.navigate(action.route) {
                            popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                        }
                    }
                    is SwipeAction.SwitchWallet -> {
                        requestWalletSelection(action.walletId, navigateToBalance = false)
                        withTimeoutOrNull(1500.milliseconds) {
                            viewModel.walletState.first { it.activeWallet?.id == action.walletId }
                        }
                    }
                    is SwipeAction.SwitchLayer -> {
                        liquidViewModel.setActiveLayer(action.layer, walletState.activeWallet?.id)
                        withTimeoutOrNull(500.milliseconds) {
                            liquidViewModel.activeLayer.first { it == action.layer }
                        }
                        action.exitTransferRoute?.let { route ->
                            val isCenterRoute =
                                route == Screen.Layer2Center.route ||
                                    route == Screen.Swap.route ||
                                    route == Screen.SparkTransfer.route ||
                                    route == Screen.ArkTransfer.route ||
                                    route == Screen.LightningNodeChannels.route
                            val popped = if (isCenterRoute) navController.popBackStack() else false
                            if (!popped) {
                                val fallbackRoute =
                                    if (isCenterRoute) {
                                        Screen.Receive.route
                                    } else {
                                        Screen.Balance.route
                                    }
                                navController.navigate(fallbackRoute) {
                                    popUpTo(route) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                }

                // The screen swap happens while the scrim is fully opaque, then the new page
                // fades in. No horizontal motion is applied to either page.
                withFrameNanos { }
                withFrameNanos { }
                fadeScrimTo(0f, 120f)
                transitioning = false
                if (changesRoute) suppressNavTransition = false
                pendingSwipe = null
            }

            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .pointerInput(
                        swipeMode,
                        isMainScreen,
                        currentDestination?.route,
                        activeLayer,
                        filteredWallets,
                        activeWalletId,
                        isLayer2Available,
                        isActiveWalletLiquidWatchOnly,
                        isLayer1EnabledForWallet,
                    ) {
                        if (!isMainScreen) {
                            return@pointerInput
                        }

                        val screenWidth = size.width.toFloat()
                        val threshold = screenWidth * 0.15f
                        val velocityThreshold = 600f
                        val route = currentDestination?.route
                        val screens = listOf(Screen.Receive.route, Screen.Balance.route, Screen.Send.route)
                        val screenIdx = screens.indexOf(route)
                        val isTransferRoute =
                            route == Screen.Layer2Center.route ||
                                route == Screen.Swap.route ||
                                route == Screen.SparkTransfer.route ||
                                route == Screen.ArkTransfer.route ||
                                route == Screen.LightningNodeChannels.route
                        val walletIds = filteredWallets.map { it.id }
                        val walletIdx = walletIds.indexOf(activeWalletId)

                        fun canSwipeBackward(): Boolean =
                            when (swipeMode) {
                                SecureStorage.SWIPE_MODE_SEND_RECEIVE ->
                                    screenIdx in 0 until screens.lastIndex
                                SecureStorage.SWIPE_MODE_WALLETS -> walletIds.size > 1 && walletIdx >= 0
                                SecureStorage.SWIPE_MODE_LAYERS ->
                                    isLayer2Available &&
                                        if (isTransferRoute) {
                                            true
                                        } else {
                                            !isActiveWalletLiquidWatchOnly && activeLayer == WalletLayer.LAYER1
                                        }
                                else -> false
                            }

                        /** Rightward swipes navigate left unless the current screen is the leftmost. */
                        fun canSwipeForward(): Boolean =
                            when (swipeMode) {
                                SecureStorage.SWIPE_MODE_SEND_RECEIVE -> screenIdx > 0
                                SecureStorage.SWIPE_MODE_WALLETS -> walletIds.size > 1 && walletIdx >= 0
                                SecureStorage.SWIPE_MODE_LAYERS ->
                                    if (isTransferRoute) {
                                        isLayer1EnabledForWallet
                                    } else {
                                        isLayer2Available && activeLayer == WalletLayer.LAYER2
                                    }
                                else -> false
                            }

                        /** Leftmost screen of the active mode: a rightward swipe opens the drawer there. */
                        fun opensDrawerForward(): Boolean =
                            when (swipeMode) {
                                // No navigation pager is configured, so every main screen is an edge.
                                SecureStorage.SWIPE_MODE_DISABLED -> true
                                SecureStorage.SWIPE_MODE_SEND_RECEIVE -> screenIdx == 0
                                // Wallet swiping is a two-way loop, so it has no left edge.
                                SecureStorage.SWIPE_MODE_WALLETS -> false
                                SecureStorage.SWIPE_MODE_LAYERS -> !isTransferRoute && activeLayer == WalletLayer.LAYER1
                                else -> false
                            }

                        fun resolveForwardAction(): SwipeAction? =
                            when (swipeMode) {
                                SecureStorage.SWIPE_MODE_SEND_RECEIVE ->
                                    if (screenIdx > 0) {
                                        // Skip Balance: this mode moves directly between Send and
                                        // Receive.
                                        SwipeAction.NavigateTab(Screen.Receive.route)
                                    } else {
                                        null
                                    }
                                SecureStorage.SWIPE_MODE_WALLETS -> {
                                    if (walletIds.size <= 1 || walletIdx < 0) {
                                        null
                                    } else {
                                        val targetIdx = if (walletIdx > 0) walletIdx - 1 else walletIds.lastIndex
                                        SwipeAction.SwitchWallet(walletIds[targetIdx])
                                    }
                                }
                                SecureStorage.SWIPE_MODE_LAYERS -> {
                                    val targetLayer =
                                        if (isTransferRoute) {
                                            if (isLayer1EnabledForWallet) WalletLayer.LAYER1 else null
                                        } else if (activeLayer == WalletLayer.LAYER2) {
                                            WalletLayer.LAYER1
                                        } else {
                                            null
                                        }
                                    targetLayer?.let {
                                        SwipeAction.SwitchLayer(it, exitTransferRoute = route.takeIf { isTransferRoute })
                                    }
                                }
                                else -> null
                            }

                        fun resolveBackwardAction(): SwipeAction? =
                            when (swipeMode) {
                                SecureStorage.SWIPE_MODE_SEND_RECEIVE ->
                                    if (screenIdx in 0 until screens.lastIndex) {
                                        // Skip Balance: this mode moves directly between Receive and
                                        // Send.
                                        SwipeAction.NavigateTab(Screen.Send.route)
                                    } else {
                                        null
                                    }
                                SecureStorage.SWIPE_MODE_WALLETS -> {
                                    if (walletIds.size <= 1 || walletIdx < 0) {
                                        null
                                    } else {
                                        val targetIdx = if (walletIdx < walletIds.lastIndex) walletIdx + 1 else 0
                                        SwipeAction.SwitchWallet(walletIds[targetIdx])
                                    }
                                }
                                SecureStorage.SWIPE_MODE_LAYERS -> {
                                    if (!isLayer2Available) return null
                                    val targetLayer =
                                        if (isTransferRoute) {
                                            WalletLayer.LAYER2
                                        } else if (activeLayer == WalletLayer.LAYER1) {
                                            WalletLayer.LAYER2
                                        } else {
                                            null
                                        }
                                    targetLayer?.let {
                                        SwipeAction.SwitchLayer(it, exitTransferRoute = route.takeIf { isTransferRoute })
                                    }
                                }
                                else -> null
                            }

                        val backwardAllowed = canSwipeBackward()
                        val forwardNavigates = canSwipeForward()
                        val forwardOpensDrawer = opensDrawerForward()

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            var total = 0f

                            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                change.consume()
                                total += over
                                tracker.addPosition(change.uptimeMillis, change.position)
                            }

                            // Ignore a new gesture while the committed transition is running.
                            if (drag != null && !transitioning) {
                                // The current page stays completely stationary. A committed swipe
                                // fades to the background, swaps the page underneath, then fades in.
                                val ok = horizontalDrag(drag.id) { change ->
                                    total += change.positionChange().x
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                }

                                fun startCommit(action: SwipeAction) {
                                    if (transitioning) return
                                    transitioning = true
                                    scope.launch {
                                        fadeScrimTo(1f, 60f)
                                        pendingSwipe = PendingSwipe(action)
                                    }
                                }

                                val velocity = tracker.calculateVelocity().x
                                val committed =
                                    ok && !transitioning &&
                                        (abs(total) > threshold ||
                                            (abs(velocity) > velocityThreshold && velocity * total > 0))
                                when {
                                    !committed -> Unit
                                    total > 0 && forwardOpensDrawer -> {
                                        scope.launch { drawerState.open() }
                                    }
                                    total > 0 && forwardNavigates -> {
                                        val action = resolveForwardAction()
                                        if (action != null) startCommit(action)
                                    }
                                    total < 0 && backwardAllowed -> {
                                        val action = resolveBackwardAction()
                                        if (action != null) startCommit(action)
                                    }
                                }
                            }
                        }
                    },
            ) {
                // Checksum helper -> import handoff. Kept in plain composition memory on
                // purpose: the saved-state handle would persist the seed into the saved
                // instance-state Bundle (M3).
                var checksumHandoff by remember { mutableStateOf<String?>(null) }
                NavHost(
                    navController = navController,
                    startDestination = Screen.Balance.route,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        if (suppressNavTransition) fadeIn(tween(0)) else fadeIn(tween(200))
                    },
                    exitTransition = {
                        if (suppressNavTransition) fadeOut(tween(0)) else fadeOut(tween(200))
                    },
                    popEnterTransition = {
                        if (suppressNavTransition) fadeIn(tween(0)) else fadeIn(tween(200))
                    },
                    popExitTransition = {
                        if (suppressNavTransition) fadeOut(tween(0)) else fadeOut(tween(200))
                    },
                ) {
                    val toggleLayer1Denomination = {
                        val next = if (layer1Denomination == SecureStorage.DENOMINATION_SATS) {
                            SecureStorage.DENOMINATION_BTC
                        } else {
                            SecureStorage.DENOMINATION_SATS
                        }
                        viewModel.setDenomination(next)
                    }
                    val toggleLayer2Denomination = {
                        val next = if (layer2Denomination == SecureStorage.DENOMINATION_SATS) {
                            SecureStorage.DENOMINATION_BTC
                        } else {
                            SecureStorage.DENOMINATION_SATS
                        }
                        liquidViewModel.setDenomination(next)
                    }

                    composable(Screen.Receive.route) {
                        ObserveDerivedWalletSnapshots(viewModel, liquidViewModel)
                        val receiveUtxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                        val spendUnconfirmedPref = viewModel.getSpendUnconfirmed()
                        val hasSpendablePayjoinUtxo =
                            remember(receiveUtxos, spendUnconfirmedPref) {
                                receiveUtxos.any { utxo ->
                                    !utxo.isFrozen &&
                                        !utxo.isSuspectedDust &&
                                        !utxo.isPayjoinReserved &&
                                        !utxo.isSilentPayment &&
                                        (utxo.isConfirmed || spendUnconfirmedPref)
                                }
                            }
                        // Fetch price when entering Receive screen
                        LaunchedEffect(Unit) {
                            viewModel.fetchBtcPrice()
                        }
                        // One-shot initial tab (e.g. Boarding top-up → on-chain); reset on leave.
                        DisposableEffect(Unit) {
                            onDispose {
                                arkReceiveInitialKind = ArkReceiveKind.ARK_ADDRESS
                            }
                        }
                        if (isLayer2Available) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                LayerSwitcher(
                                    activeLayer = activeLayer,
                                    onLayerSelected = { layer ->
                                        liquidViewModel.setActiveLayer(layer, walletState.activeWallet?.id)
                                    },
                                    isSwapEnabled = swapEnabledForWallet,
                                    isLayer1Enabled = isLayer1EnabledForWallet,
                                    layer2Color = layer2Accent,
                                    layer2Label = layer2Label,
                                    centerMode = layerSwitcherCenterMode,
                                    onSwap = openLayer2Transfer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (activeLayer == WalletLayer.LAYER2) {
                                        if (isLightningAvailable) {
                                            LightningNodeReceiveScreen(
                                                receiveState = lightningReceiveState,
                                                isConnected = visibleLightningConnected,
                                                isConnecting = visibleLightningConnecting,
                                                connectionTarget = visibleLightningState.displayTarget(),
                                                walletId = activeWalletId,
                                                denomination = layer2Denomination,
                                                privacyMode = privacyMode,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                lightningAddress = lightningNodeLightningAddress,
                                                onSaveLightningAddress = { address ->
                                                    val walletId = activeWalletObj?.id
                                                        ?: return@LightningNodeReceiveScreen false
                                                    lightningNodeViewModel.setLightningAddress(
                                                        walletId,
                                                        address,
                                                    )
                                                },
                                                onClearLightningAddress = {
                                                    activeWalletObj?.id?.let {
                                                        lightningNodeViewModel.clearLightningAddress(it)
                                                    }
                                                },
                                                onCreateInvoice = { amount, description ->
                                                    lightningNodeViewModel.createInvoice(
                                                        amount,
                                                        description.orEmpty(),
                                                    )
                                                },
                                                onReset = { lightningNodeViewModel.resetReceiveState() },
                                                onOpenConnectionSettings = {
                                                    navController.navigate(
                                                        Screen.LightningNodeConnection.createRoute(
                                                            activeWalletObj?.id,
                                                        ),
                                                    )
                                                },
                                                onToggleDenomination = toggleLayer2Denomination,
                                            )
                                        } else if (isSparkAvailable) {
                                            var knownSparkTokens by remember(activeWalletId) {
                                                mutableStateOf(emptyList<SparkToken>())
                                            }
                                            // Off the composition path - encrypted-prefs
                                            // reads decrypt per key. Refreshes when
                                            // balances change (held tokens auto-register).
                                            LaunchedEffect(activeWalletId, visibleSparkState.tokenBalances) {
                                                knownSparkTokens =
                                                    withContext(Dispatchers.IO) {
                                                        activeWalletId?.let { sparkViewModel.getKnownSparkTokens(it) }
                                                            .orEmpty()
                                                    }
                                            }
                                            SparkReceiveScreen(
                                                receiveState = sparkReceiveState,
                                                sparkAddressLabels = sparkAddressLabels,
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                privacyMode = privacyMode,
                                                onReceive = { kind, amount, description, forceNew, tokenIdentifier, tokenAmount ->
                                                    sparkViewModel.receive(kind, amount, description, forceNew, tokenIdentifier, tokenAmount)
                                                },
                                                onSaveAddressLabel = { addressOrRequest, label ->
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.saveSparkAddressLabel(walletId, addressOrRequest, label)
                                                    }
                                                },
                                                onResetReceive = { sparkViewModel.resetReceiveState() },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                pendingLnInvoice = sparkPendingLnInvoice,
                                                onPrimeLnInvoice = { sparkViewModel.primeLnInvoiceFromCache() },
                                                walletId = activeWalletId,
                                                walletReady = loadedSparkWalletId == activeWalletId,
                                                tokenBalances = visibleSparkState.tokenBalances,
                                                knownTokens = knownSparkTokens,
                                                onResolveToken = { id -> sparkViewModel.resolveSparkToken(id) },
                                                onRememberToken = { token ->
                                                    activeWalletId?.let { sparkViewModel.rememberSparkToken(it, token) }
                                                },
                                            )
                                        } else if (isArkAvailable) {
                                            ArkReceiveScreen(
                                                receiveState = arkReceiveState,
                                                arkAddressLabels = arkAddressLabels,
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                privacyMode = privacyMode,
                                                walletId = activeWalletId,
                                                // Handle open is enough to mint addresses; don't wait
                                                // for full ASP hydrate / balance paint.
                                                walletReady = loadedArkWalletId == activeWalletId,
                                                initialKind = arkReceiveInitialKind,
                                                onPrimeCachedReceive = {
                                                    arkViewModel.primeReceiveFromCache(activeWalletId)
                                                },
                                                onPrimeCachedReceiveKind = { kind ->
                                                    arkViewModel.primeReceiveKindFromCache(activeWalletId, kind)
                                                },
                                                onReceive = { kind, amount, description, forceNew ->
                                                    arkViewModel.receive(kind, amount, description, forceNew)
                                                },
                                                onSaveAddressLabel = { address, label ->
                                                    activeWalletId?.let { walletId ->
                                                        arkViewModel.saveAddressLabel(walletId, address, label)
                                                    }
                                                },
                                                onResetReceive = {
                                                    arkReceiveInitialKind = ArkReceiveKind.ARK_ADDRESS
                                                    arkViewModel.resetReceiveState()
                                                },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                isOnchainDepositAvailable =
                                                    !arkViewModel.hasBip39Passphrase(activeWalletId),
                                                dateFormat = balanceDateFormat,
                                            )
                                        } else {
                                            LiquidReceiveScreen(
                                                liquidAddress = liquidState.currentAddress,
                                                walletId = activeWalletId,
                                                currentAddressLabel = liquidState.currentAddressLabel,
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                privacyMode = privacyMode,
                                                onEnsureLiquidAddress = { liquidViewModel.ensureLiquidAddress() },
                                                onGenerateLiquidAddress = { liquidViewModel.generateFreshLiquidAddress() },
                                                onSaveLiquidAddressLabel = { address, label ->
                                                    activeWalletId?.let { walletId ->
                                                        liquidViewModel.saveLiquidAddressLabel(walletId, address, label)
                                                    }
                                                },
                                                onShowAllAddresses = { navController.navigate(Screen.AllAddresses.route) },
                                                onShowAllUtxos = { navController.navigate(Screen.AllUtxos.route) },
                                                onToggleDenomination = toggleLayer2Denomination,

                                            )
                                        }
                                    } else if (isLightningAvailable) {
                                        LightningNodeOnchainReceiveScreen(
                                            state = lightningOnchainState,
                                            denomination = layer1Denomination,
                                            btcPrice = btcPrice,
                                            fiatCurrency = priceCurrency,
                                            privacyMode = privacyMode,
                                            isNodeConnected = visibleLightningConnected,
                                            isNodeConnecting = visibleLightningConnecting,
                                            connectionTarget = visibleLightningState.displayTarget(),
                                            walletId = activeWalletId,
                                            onGenerateAddress = { lightningNodeViewModel.generateOnchainAddress() },
                                            onShowAllAddresses = {
                                                navController.navigate(Screen.AllAddresses.route)
                                            },
                                            onShowAllUtxos = {
                                                navController.navigate(Screen.AllUtxos.route)
                                            },
                                            onToggleDenomination = toggleLayer1Denomination,
                                        )
                                    } else {
                                        ReceiveScreen(
                                            walletState = walletState,
                                            denomination = layer1Denomination,
                                            btcPrice = btcPrice,
                                            fiatCurrency = priceCurrency,
                                            privacyMode = privacyMode,
                                            onGenerateAddress = { viewModel.getNewAddress() },
                                            onSaveLabel = { address, label -> viewModel.saveAddressLabel(address, label) },
                                            onShowAllAddresses = { navController.navigate(Screen.AllAddresses.route) },
                                            onShowAllUtxos = { navController.navigate(Screen.AllUtxos.route) },
                                            onToggleDenomination = toggleLayer1Denomination,
                                            silentReceivePreferred = viewModel.getSilentPaymentReceiveMode(),
                                            onSilentReceiveChange = { viewModel.setSilentPaymentReceiveMode(it) },
                                            silentScanDisclosureAcknowledged = viewModel.hasAcknowledgedSilentPaymentScanDisclosure(),
                                            onAcknowledgeSilentScanDisclosure = { viewModel.acknowledgeSilentPaymentScanDisclosure() },
                                            spScanTipHeight = viewModel.getSpScanTipHeight(),
                                            spScanMinHeight = viewModel.getSpScanStartMinHeight(),
                                            onApplySilentScanStartHeight = { viewModel.setSilentPaymentScanStartHeight(it) },
                                            onOpenServerSettings = { navController.navigate(Screen.ElectrumConfig.route) },
                                            onRefreshSilentPaymentCapability = { viewModel.refreshSilentPaymentCapability() },
                                            payjoinEnabled = viewModel.isPayjoinEnabled(),
                                            hasSpendablePayjoinUtxo = hasSpendablePayjoinUtxo,
                                            payjoinState = payjoinState,
                                            payjoinTorEnabled = viewModel.isPayjoinTorEnabled(),
                                            onPayjoinTorEnabledChange = { viewModel.setPayjoinTorEnabled(it) },
                                            torStatus = torState.status,
                                            torBootstrapProgress = torState.bootstrapProgress,
                                            onStartPayjoinReceive = { amountSats, label ->
                                                requireSpendAuth { viewModel.startPayjoinReceiveSession(amountSats, label) }
                                            },
                                            onCancelPayjoinReceive = { id -> viewModel.cancelPayjoinReceiverSession(id) },
                                            onBroadcastPayjoinFallback = { id -> viewModel.broadcastPayjoinReceiverFallback(id) },
                                            onConfirmPayjoinSpend = { id ->
                                                requireSpendAuth { viewModel.confirmPayjoinReceiverSpend(id) }
                                            },
                                            onDismissPayjoinReceive = { viewModel.dismissPayjoinSession(PayjoinRole.RECEIVER) },
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize().padding(top = 10.dp)) {
                                ReceiveScreen(
                                    walletState = walletState,
                                    denomination = layer1Denomination,
                                    btcPrice = btcPrice,
                                    fiatCurrency = priceCurrency,
                                    privacyMode = privacyMode,
                                    onGenerateAddress = { viewModel.getNewAddress() },
                                    onSaveLabel = { address, label -> viewModel.saveAddressLabel(address, label) },
                                    onShowAllAddresses = { navController.navigate(Screen.AllAddresses.route) },
                                    onShowAllUtxos = { navController.navigate(Screen.AllUtxos.route) },
                                    onToggleDenomination = toggleLayer1Denomination,
                                    silentReceivePreferred = viewModel.getSilentPaymentReceiveMode(),
                                    onSilentReceiveChange = { viewModel.setSilentPaymentReceiveMode(it) },
                                    silentScanDisclosureAcknowledged = viewModel.hasAcknowledgedSilentPaymentScanDisclosure(),
                                    onAcknowledgeSilentScanDisclosure = { viewModel.acknowledgeSilentPaymentScanDisclosure() },
                                    spScanTipHeight = viewModel.getSpScanTipHeight(),
                                    spScanMinHeight = viewModel.getSpScanStartMinHeight(),
                                    onApplySilentScanStartHeight = { viewModel.setSilentPaymentScanStartHeight(it) },
                                    onOpenServerSettings = { navController.navigate(Screen.ElectrumConfig.route) },
                                    onRefreshSilentPaymentCapability = { viewModel.refreshSilentPaymentCapability() },
                                    payjoinEnabled = viewModel.isPayjoinEnabled(),
                                    hasSpendablePayjoinUtxo = hasSpendablePayjoinUtxo,
                                    payjoinState = payjoinState,
                                    payjoinTorEnabled = viewModel.isPayjoinTorEnabled(),
                                    onPayjoinTorEnabledChange = { viewModel.setPayjoinTorEnabled(it) },
                                    torStatus = torState.status,
                                    torBootstrapProgress = torState.bootstrapProgress,
                                    onStartPayjoinReceive = { amountSats, label ->
                                        requireSpendAuth { viewModel.startPayjoinReceiveSession(amountSats, label) }
                                    },
                                    onCancelPayjoinReceive = { id -> viewModel.cancelPayjoinReceiverSession(id) },
                                    onBroadcastPayjoinFallback = { id -> viewModel.broadcastPayjoinReceiverFallback(id) },
                                    onConfirmPayjoinSpend = { id ->
                                        requireSpendAuth { viewModel.confirmPayjoinReceiverSpend(id) }
                                    },
                                    onDismissPayjoinReceive = { viewModel.dismissPayjoinSession(PayjoinRole.RECEIVER) },
                                )
                            }
                        }
                    }
                    composable(Screen.Balance.route) {
                        // Fetch price when entering Balance screen
                        LaunchedEffect(Unit) {
                            viewModel.fetchBtcPrice()
                        }
                        val addressLabels by viewModel.addressLabels.collectAsStateWithLifecycle()
                        val transactionLabels by viewModel.transactionLabels.collectAsStateWithLifecycle()
                        val liquidAddressLabels by liquidViewModel.liquidAddressLabels.collectAsStateWithLifecycle()
                        val liquidTransactionLabels by liquidViewModel.liquidTransactionLabels.collectAsStateWithLifecycle()
                        val sparkAddressLabels by sparkViewModel.sparkAddressLabels.collectAsStateWithLifecycle()
                        val sparkTransactionLabels by sparkViewModel.sparkTransactionLabels.collectAsStateWithLifecycle()
                        val sparkTransactionSources by sparkViewModel.sparkTransactionSources.collectAsStateWithLifecycle()
                        val balanceDustUtxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                        val balanceDustCount = balanceDustUtxos.count { it.isSuspectedDust && !it.isFrozen }

                        val handleScanQrResult: (String) -> Unit = { code ->
                            handleParsedSendInput(code.trim())
                        }
                        val handleLayer2ScanQrResult: (String) -> Unit = { code ->
                            handleLayer2SendInput(code.trim())
                        }

                        if (isLayer2Available) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                LayerSwitcher(
                                    activeLayer = activeLayer,
                                    onLayerSelected = { layer ->
                                        liquidViewModel.setActiveLayer(layer, walletState.activeWallet?.id)
                                    },
                                    isSwapEnabled = swapEnabledForWallet,
                                    isLayer1Enabled = isLayer1EnabledForWallet,
                                    layer2Color = layer2Accent,
                                    layer2Label = layer2Label,
                                    centerMode = layerSwitcherCenterMode,
                                    onSwap = openLayer2Transfer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (activeLayer == WalletLayer.LAYER2) {
                                        if (isLightningAvailable) {
                                            LightningNodeBalanceScreen(
                                                state = visibleLightningState,
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                historicalBtcPrices = historicalTxBtcPrices,
                                                showHistoricalTxPrices = showHistoricalTxPrices,
                                                onShowHistoricalTxPricesChange = {
                                                    showHistoricalTxPrices = it
                                                },
                                                privacyMode = privacyMode,
                                                dateFormat = balanceDateFormat,
                                                onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                                onRefresh = { lightningNodeViewModel.refresh() },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                onOpenConnectionSettings = {
                                                    navController.navigate(
                                                        Screen.LightningNodeConnection.createRoute(
                                                            activeWalletObj?.id,
                                                        ),
                                                    )
                                                },
                                                onQuickReceive = {
                                                    lightningNodeViewModel.createInvoice(
                                                        amountSats = null,
                                                        description = "",
                                                    )
                                                },
                                                quickReceiveState = lightningReceiveState,
                                                onScanQrResult = { code ->
                                                    handleParsedSendInput(code)
                                                },
                                                onSavePaymentLabel = { payment, label ->
                                                    lightningNodeViewModel.savePaymentLabel(payment, label)
                                                },
                                                onDeletePaymentLabel = { payment ->
                                                    lightningNodeViewModel.deletePaymentLabel(payment)
                                                },
                                            )
                                        } else if (isSparkAvailable) {
                                            val sparkExitFlowForBanner by
                                                sparkViewModel.exitFlow.collectAsStateWithLifecycle()
                                            SparkBalanceScreen(
                                                isExitInProgress =
                                                    sparkExitFlowForBanner is SparkExitFlowState.InProgress ||
                                                        sparkExitFlowForBanner is SparkExitFlowState.RedoRequired,
                                                sparkState = visibleSparkState,
                                                receiveState = sparkReceiveState,
                                                layer1Transactions = walletState.transactions,
                                                layer1BlockHeight = walletState.blockHeight,
                                                mempoolUrl = mempoolUrl,
                                                mempoolServer = mempoolServer,
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                historicalBtcPrices = historicalTxBtcPrices,
                                                showHistoricalTxPrices = showHistoricalTxPrices,
                                                dateFormat = balanceDateFormat,
                                                onShowHistoricalTxPricesChange = { showHistoricalTxPrices = it },
                                                privacyMode = privacyMode,
                                                sparkAddressLabels = sparkAddressLabels,
                                                sparkTransactionLabels = sparkTransactionLabels,
                                                sparkTransactionSources = sparkTransactionSources,
                                                onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                                onRefresh = { sparkViewModel.refresh() },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                onQuickReceive = {
                                                    sparkViewModel.receive(SparkReceiveKind.SPARK_ADDRESS)
                                                },
                                                onScanQrResult = handleLayer2ScanQrResult,
                                                onSaveSparkTransactionLabel = { paymentId, label ->
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.saveSparkTransactionLabel(walletId, paymentId, label)
                                                    }
                                                },
                                                onSaveSparkAddressLabel = { addressOrRequest, label ->
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.saveSparkAddressLabel(walletId, addressOrRequest, label)
                                                    }
                                                },
                                                onDeleteSparkTransactionLabel = { paymentId ->
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.deleteSparkTransactionLabel(walletId, paymentId)
                                                    }
                                                },
                                                onDeleteSparkAddressLabel = { addressOrRequest ->
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.deleteSparkAddressLabel(walletId, addressOrRequest)
                                                    }
                                                },
                                                onDeleteSparkHistoryItem = { itemId ->
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.deleteSparkHistoryItem(walletId, itemId)
                                                    }
                                                },
                                                onDeleteAllSparkHistory = {
                                                    activeWalletId?.let { walletId ->
                                                        sparkViewModel.deleteAllSparkHistory(walletId)
                                                    }
                                                },
                                                onOpenExit = {
                                                    sparkViewModel.setExitLeafScope(SparkExitLeafScope.AUTO)
                                                    navController.navigate(Screen.SparkExit.route)
                                                },
                                                onOpenRecovery = {
                                                    sparkViewModel.setExitLeafScope(
                                                        SparkExitLeafScope.RECOVERABLE_ONLY,
                                                    )
                                                    navController.navigate(Screen.SparkExit.route)
                                                },
                                                onFetchInstantClaimQuote = { txid, vout ->
                                                    sparkViewModel.fetchDepositClaimQuote(txid, vout)
                                                },
                                                onClaimDepositNow = { quote, feeSats ->
                                                    requireSpendAuth {
                                                        scope.launch {
                                                            try {
                                                                // claimDepositNow refreshes wallet state
                                                                // itself. A Deferred outcome is ordinary:
                                                                // the ceiling stands and the SDK retries
                                                                // on its own - say so, don't error.
                                                                when (
                                                                    sparkViewModel.claimDepositNow(
                                                                        quote.txid,
                                                                        quote.vout,
                                                                        quote.amountSats,
                                                                        feeSats,
                                                                    )
                                                                ) {
                                                                    is SparkClaimOutcome.Settled ->
                                                                        snackbarHostState.showSnackbar(
                                                                            sparkDepositClaimDoneMessage,
                                                                        )
                                                                    SparkClaimOutcome.Submitted ->
                                                                        snackbarHostState.showSnackbar(
                                                                            sparkDepositClaimSubmittedMessage,
                                                                        )
                                                                    is SparkClaimOutcome.Deferred ->
                                                                        snackbarHostState.showSnackbar(
                                                                            sparkDepositClaimDeferredMessage,
                                                                        )
                                                                }
                                                            } catch (e: CancellationException) {
                                                                throw e
                                                            } catch (e: Exception) {
                                                                snackbarHostState.showSnackbar(
                                                                    sparkErrorMessage(e),
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                            )
                                        } else if (isArkAvailable) {
                                            ArkBalanceScreen(
                                                arkState = visibleArkState,
                                                receiveState = arkReceiveState,
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                historicalBtcPrices = historicalTxBtcPrices,
                                                showHistoricalTxPrices = showHistoricalTxPrices,
                                                onShowHistoricalTxPricesChange = { showHistoricalTxPrices = it },
                                                privacyMode = privacyMode,
                                                dateFormat = balanceDateFormat,
                                                layer1Transactions = walletState.transactions,
                                                layer1BlockHeight = walletState.blockHeight,
                                                mempoolUrl = mempoolUrl,
                                                mempoolServer = mempoolServer,
                                                arkExplorer = arkExplorer,
                                                arkExplorerUrl = arkExplorerUrl,
                                                movementLabels = arkMovementLabels,
                                                addressLabels = arkAddressLabels,
                                                onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                                onRefresh = { arkViewModel.refresh() },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                onQuickReceive = {
                                                    arkViewModel.receive(ArkReceiveKind.ARK_ADDRESS)
                                                },
                                                onScanQrResult = handleLayer2ScanQrResult,
                                                onSaveMovementLabel = { movementId, label ->
                                                    activeWalletId?.let { walletId ->
                                                        arkViewModel.saveMovementLabel(walletId, movementId, label)
                                                    }
                                                },
                                                onDeleteMovementFromHistory = { movementId ->
                                                    activeWalletId?.let { walletId ->
                                                        arkViewModel.deleteArkMovementFromHistory(
                                                            walletId,
                                                            movementId,
                                                        )
                                                    }
                                                },
                                                onDeleteAllMovementsFromHistory = {
                                                    activeWalletId?.let { walletId ->
                                                        arkViewModel.deleteAllArkMovementsFromHistory(walletId)
                                                    }
                                                },
                                                onOpenLifecycle = {
                                                    navController.navigate(Screen.ArkLifecycle.createRoute())
                                                },
                                                onOpenRefresh = {
                                                    navController.navigate(
                                                        Screen.ArkLifecycle.createRoute(ArkManageTab.REFRESH.name),
                                                    )
                                                },
                                                onOpenArkBackup = {
                                                    navController.navigate(
                                                        Screen.ArkLifecycle.createRoute(ArkManageTab.BACKUP.name),
                                                    )
                                                },
                                                onQuickRefreshVtxos = {
                                                    arkViewModel.quickRefreshVtxos()
                                                },
                                                isDbBackupProtected =
                                                    remember(
                                                        visibleArkState.walletId,
                                                        activeWalletId,
                                                        arkDbBackupProtectionRevision,
                                                        arkAutoDbBackupEnabled,
                                                        arkAutoDbBackupFolderUri,
                                                        arkAutoDbBackupLastMs,
                                                        arkLatestAutoDbBackup,
                                                    ) {
                                                        arkViewModel.isDbBackupProtected(
                                                            visibleArkState.walletId ?: activeWalletId,
                                                        )
                                                    },
                                                // Armed auto-backup that has already produced a
                                                // snapshot protects the wallet - the required
                                                // popup must not nag before the debounced write.
                                                autoDbBackupManaged =
                                                    arkAutoDbBackupEnabled &&
                                                        !arkAutoDbBackupFolderUri.isNullOrBlank() &&
                                                        (
                                                            arkAutoDbBackupLastMs > 0L ||
                                                                arkLatestAutoDbBackup != null
                                                            ),
                                                backupAlertDismissed =
                                                    (visibleArkState.walletId ?: activeWalletId)?.let { dialogWalletId ->
                                                        dialogWalletId in arkBackupAlertDismissedWalletIds
                                                    } == true,
                                                onDismissBackupAlert = {
                                                    arkViewModel.dismissBackupAlert(
                                                        visibleArkState.walletId ?: activeWalletId,
                                                    )
                                                },
                                                refreshAlertSnoozed =
                                                    (visibleArkState.walletId ?: activeWalletId)?.let { dialogWalletId ->
                                                        (arkRefreshAlertSnoozeUntilMs[dialogWalletId] ?: 0L) >
                                                            System.currentTimeMillis()
                                                    } == true,
                                                onSnoozeRefreshAlert = {
                                                    arkViewModel.snoozeRefreshAlert(
                                                        visibleArkState.walletId ?: activeWalletId,
                                                    )
                                                },
                                                autoRefreshEnabled = arkAutoDelegatedRefreshEnabled,
                                                isMailboxRescanning =
                                                    arkDbTransferInProgress ==
                                                        ArkDbTransferProgress.RESCANNING,
                                                onOpenBoarding = {
                                                    navController.navigate(
                                                        Screen.ArkLifecycle.createRoute(
                                                            ArkManageTab.BOARDING.name,
                                                        ),
                                                    )
                                                },
                                            )
                                        } else {
                                            LiquidBalanceScreen(
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                historicalBtcPrices = historicalTxBtcPrices,
                                                showHistoricalTxPrices = showHistoricalTxPrices,
                                                dateFormat = balanceDateFormat,
                                                onShowHistoricalTxPricesChange = { showHistoricalTxPrices = it },
                                                privacyMode = privacyMode,
                                                liquidExplorer = liquidExplorer,
                                                liquidExplorerUrl = liquidViewModel.getLiquidExplorerUrl(),
                                                onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                                liquidAddressLabels = liquidAddressLabels,
                                                liquidTransactionLabels = liquidTransactionLabels,
                                                onSaveLiquidTransactionLabel = { txid, label ->
                                                    activeWalletId?.let { walletId ->
                                                        liquidViewModel.saveLiquidTransactionLabel(walletId, txid, label)
                                                    }
                                                },
                                                onDeleteLiquidTransactionLabel = { txid ->
                                                    activeWalletId?.let { walletId ->
                                                        liquidViewModel.deleteLiquidTransactionLabel(walletId, txid)
                                                    }
                                                },
                                                onDeleteLiquidTransactionFromHistory = { txid ->
                                                    liquidViewModel.deleteLiquidTransactionFromHistory(txid)
                                                },
                                                onDeleteAllLiquidTransactionsFromHistory = {
                                                    liquidViewModel.deleteAllLiquidTransactionsFromHistory()
                                                },
                                                onSaveLiquidAddressLabelFromTransaction = { address, label ->
                                                    activeWalletId?.let { walletId ->
                                                        liquidViewModel.saveLiquidAddressLabel(walletId, address, label)
                                                    }
                                                },
                                                onDeleteLiquidAddressLabelFromTransaction = { address ->
                                                    activeWalletId?.let { walletId ->
                                                        liquidViewModel.deleteLiquidAddressLabel(walletId, address)
                                                    }
                                                },
                                                searchTransactions = { query, includeSwap, includeNative, includeUsdt, limit ->
                                                    liquidViewModel.searchTransactions(
                                                        query = query,
                                                        includeSwap = includeSwap,
                                                        includeNative = includeNative,
                                                        includeUsdt = includeUsdt,
                                                        limit = limit,
                                                    )
                                                },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                onScanQrResult = handleLayer2ScanQrResult,
                                                liquidState = visibleLiquidState,
                                                onSyncLiquid = { liquidViewModel.syncLiquidWallet() },
                                                isLiquidConnected = isLiquidConnected,
                                                isLiquidConnecting = showLiquidConnecting,
                                                liquidBannerDismissed = liquidBannerDismissed,
                                                hasLiquidServerConfigured =
                                                    liquidServersState.hasUserSelectedServer &&
                                                        liquidServersState.activeServerId != null,
                                                onConnectLiquidServer = {
                                                    liquidServersState.activeServerId?.let(liquidViewModel::connectToLiquidServer)
                                                },
                                                onOpenLiquidServerSettings = {
                                                    navController.navigate(Screen.LiquidServerConfig.route) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                                onDismissLiquidBanner = {
                                                    liquidViewModel.dismissLiquidConnectionBanner()
                                                },
                                            )
                                        }
                                    } else if (isLightningAvailable) {
                                        LightningNodeOnchainBalanceScreen(
                                            state = lightningOnchainState,
                                            denomination = layer1Denomination,
                                            privacyMode = privacyMode,
                                            btcPrice = btcPrice,
                                            fiatCurrency = priceCurrency,
                                            historicalBtcPrices = historicalTxBtcPrices,
                                            showHistoricalTxPrices = showHistoricalTxPrices,
                                            onShowHistoricalTxPricesChange = {
                                                showHistoricalTxPrices = it
                                            },
                                            dateFormat = balanceDateFormat,
                                            mempoolUrl = mempoolUrl,
                                            mempoolServer = mempoolServer,
                                            isNodeConnected = visibleLightningConnected,
                                            isNodeConnecting = visibleLightningConnecting,
                                            connectionTarget = visibleLightningState.displayTarget(),
                                            onRefresh = { lightningNodeViewModel.refresh() },
                                            onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                            onToggleDenomination = toggleLayer1Denomination,
                                            onScanQrResult = { code ->
                                                handleParsedSendInput(code)
                                            },
                                            onOpenConnectionSettings = {
                                                navController.navigate(
                                                    Screen.LightningNodeConnection.createRoute(
                                                        activeWalletId,
                                                    ),
                                                )
                                            },
                                            feeEstimationState = feeEstimationState,
                                            minFeeRate = lightningMinFeeRate,
                                            onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                                            onBumpFee = { txid, feeRate ->
                                                requireSpendAuth {
                                                    lightningNodeViewModel.bumpOnchainFee(
                                                        parentTxid = txid,
                                                        satPerVbyte = feeRate,
                                                    )
                                                }
                                            },
                                            canBumpFee = { txid, confirmations ->
                                                lightningNodeViewModel.canBumpOnchainFee(
                                                    txid,
                                                    confirmations,
                                                )
                                            },
                                            onSaveOnchainLabel = { txid, label ->
                                                lightningNodeViewModel.saveOnchainLabel(txid, label)
                                            },
                                            onDeleteOnchainLabel = { txid ->
                                                lightningNodeViewModel.deleteOnchainLabel(txid)
                                            },
                                        )
                                    } else {
                                        BalanceScreen(
                                            walletState = walletState,
                                            denomination = layer1Denomination,
                                            mempoolUrl = mempoolUrl,
                                            mempoolServer = mempoolServer,
                                            btcPrice = btcPrice,
                                            fiatCurrency = priceCurrency,
                                            historicalBtcPrices = historicalTxBtcPrices,
                                            showHistoricalTxPrices = showHistoricalTxPrices,
                                            dateFormat = balanceDateFormat,
                                            onShowHistoricalTxPricesChange = { showHistoricalTxPrices = it },
                                            privacyMode = privacyMode,
                                            onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                            onToggleDenomination = toggleLayer1Denomination,
                                            addressLabels = addressLabels,
                                            transactionLabels = transactionLabels,
                                            feeEstimationState = feeEstimationState,
                                            minFeeRate = minFeeRate,
                                            onBumpFee = { txid, feeRate ->
                                                requireSpendAuth { viewModel.bumpFee(txid, feeRate) }
                                            },
                                            onCpfp = { txid, feeRate ->
                                                requireSpendAuth { viewModel.cpfp(txid, feeRate) }
                                            },
                                            onRedirectTransaction = { txid, feeRate, destinationAddress ->
                                                requireSpendAuth {
                                                    viewModel.redirectTransaction(txid, feeRate, destinationAddress)
                                                }
                                            },
                                            onSaveTransactionLabel = { txid, label ->
                                                viewModel.saveTransactionLabel(txid, label)
                                            },
                                            onDeleteTransactionLabel = { txid ->
                                                viewModel.deleteTransactionLabel(txid)
                                            },
                                            onDeleteTransactionFromHistory = { txid ->
                                                viewModel.deleteTransactionFromHistory(txid)
                                            },
                                            onDeleteAllTransactionsFromHistory = {
                                                viewModel.deleteAllTransactionsFromHistory()
                                            },
                                            onSaveAddressLabelFromTransaction = { address, label ->
                                                viewModel.saveAddressLabel(address, label)
                                            },
                                            onDeleteAddressLabelFromTransaction = { address ->
                                                viewModel.deleteAddressLabel(address)
                                            },
                                            searchTransactions = { query, limit ->
                                                viewModel.searchTransactions(
                                                    query = query,
                                                    limit = limit,
                                                )
                                            },
                                            onFetchTxVsize = { txid -> viewModel.fetchTransactionVsize(txid) },
                                            onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                                            onSync = { viewModel.sync() },
                                            onManageWallets = { navController.navigate(Screen.ManageWallets.route) },
                                            onScanQrResult = handleScanQrResult,
                                            showLayer2RequiredPlaceholder = !isLayer2Enabled && isActiveWalletLiquidWatchOnly,
                                            onOpenSettings = { navController.navigate(Screen.Layer2Options.route) },
                                            isElectrumConnected = uiState.isConnected,
                                            isElectrumConnecting = uiState.isConnecting,
                                            electrumBannerDismissed = uiState.electrumBannerDismissed,
                                            hasElectrumServerConfigured =
                                                serversState.hasUserSelectedServer &&
                                                    serversState.activeServerId != null,
                                            onConnectElectrumServer = {
                                                serversState.activeServerId?.let(viewModel::connectToServer)
                                            },
                                            onOpenElectrumServerSettings = {
                                                navController.navigate(Screen.ElectrumConfig.route) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onDismissElectrumBanner = {
                                                viewModel.dismissElectrumConnectionBanner()
                                            },
                                            dustUtxoCount = balanceDustCount,
                                            onReviewDust = { navController.navigate(Screen.AllUtxos.route) },
                                            payjoinState = payjoinState,
                                            onApprovePayjoinProposal = { id ->
                                                requireSpendAuth { viewModel.approvePendingPayjoinProposal(id) }
                                            },
                                            onBroadcastPayjoinSenderFallback = { id ->
                                                if (payjoinState.activeSenderSession?.requiresSpendAuth == true) {
                                                    requireSpendAuth { viewModel.broadcastPayjoinSenderFallback(id) }
                                                } else {
                                                    viewModel.broadcastPayjoinSenderFallback(id)
                                                }
                                            },
                                            onCancelPayjoinSenderSession = { id ->
                                                viewModel.cancelPayjoinSenderSession(id)
                                            },
                                            onDismissPayjoinSenderSession = {
                                                viewModel.dismissPayjoinSession(PayjoinRole.SENDER)
                                            },
                                            onBroadcastPayjoinReceiverFallback = { id ->
                                                viewModel.broadcastPayjoinReceiverFallback(id)
                                            },
                                            onCancelPayjoinReceiverSession = { id ->
                                                viewModel.cancelPayjoinReceiverSession(id)
                                            },
                                            onConfirmPayjoinReceiverSpend = { id ->
                                                requireSpendAuth { viewModel.confirmPayjoinReceiverSpend(id) }
                                            },
                                            onDismissPayjoinReceiverSession = {
                                                viewModel.dismissPayjoinSession(PayjoinRole.RECEIVER)
                                            },
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize().padding(top = 10.dp)) {
                                BalanceScreen(
                                    walletState = walletState,
                                    denomination = layer1Denomination,
                                    mempoolUrl = mempoolUrl,
                                    mempoolServer = mempoolServer,
                                    btcPrice = btcPrice,
                                    fiatCurrency = priceCurrency,
                                    historicalBtcPrices = historicalTxBtcPrices,
                                    showHistoricalTxPrices = showHistoricalTxPrices,
                                    dateFormat = balanceDateFormat,
                                    onShowHistoricalTxPricesChange = { showHistoricalTxPrices = it },
                                    privacyMode = privacyMode,
                                    onTogglePrivacy = { viewModel.togglePrivacyMode() },
                                    onToggleDenomination = toggleLayer1Denomination,
                                    addressLabels = addressLabels,
                                    transactionLabels = transactionLabels,
                                    feeEstimationState = feeEstimationState,
                                    minFeeRate = minFeeRate,
                                    onBumpFee = { txid, feeRate ->
                                        requireSpendAuth { viewModel.bumpFee(txid, feeRate) }
                                    },
                                    onCpfp = { txid, feeRate ->
                                        requireSpendAuth { viewModel.cpfp(txid, feeRate) }
                                    },
                                    onRedirectTransaction = { txid, feeRate, destinationAddress ->
                                        requireSpendAuth {
                                            viewModel.redirectTransaction(txid, feeRate, destinationAddress)
                                        }
                                    },
                                    onSaveTransactionLabel = { txid, label ->
                                        viewModel.saveTransactionLabel(txid, label)
                                    },
                                    onDeleteTransactionLabel = { txid ->
                                        viewModel.deleteTransactionLabel(txid)
                                    },
                                    onDeleteTransactionFromHistory = { txid ->
                                        viewModel.deleteTransactionFromHistory(txid)
                                    },
                                    onDeleteAllTransactionsFromHistory = {
                                        viewModel.deleteAllTransactionsFromHistory()
                                    },
                                    onSaveAddressLabelFromTransaction = { address, label ->
                                        viewModel.saveAddressLabel(address, label)
                                    },
                                    onDeleteAddressLabelFromTransaction = { address ->
                                        viewModel.deleteAddressLabel(address)
                                    },
                                    searchTransactions = { query, limit ->
                                        viewModel.searchTransactions(
                                            query = query,
                                            limit = limit,
                                        )
                                    },
                                    onFetchTxVsize = { txid -> viewModel.fetchTransactionVsize(txid) },
                                    onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                                    onSync = { viewModel.sync() },
                                    onManageWallets = { navController.navigate(Screen.ManageWallets.route) },
                                    onScanQrResult = handleScanQrResult,
                                    showLayer2RequiredPlaceholder = !isLayer2Enabled && isActiveWalletLiquidWatchOnly,
                                    onOpenSettings = { navController.navigate(Screen.Layer2Options.route) },
                                    isElectrumConnected = uiState.isConnected,
                                    isElectrumConnecting = uiState.isConnecting,
                                    electrumBannerDismissed = uiState.electrumBannerDismissed,
                                    hasElectrumServerConfigured =
                                        serversState.hasUserSelectedServer &&
                                            serversState.activeServerId != null,
                                    onConnectElectrumServer = {
                                        serversState.activeServerId?.let(viewModel::connectToServer)
                                    },
                                    onOpenElectrumServerSettings = {
                                        navController.navigate(Screen.ElectrumConfig.route) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onDismissElectrumBanner = {
                                        viewModel.dismissElectrumConnectionBanner()
                                    },
                                    dustUtxoCount = balanceDustCount,
                                    onReviewDust = { navController.navigate(Screen.AllUtxos.route) },
                                    payjoinState = payjoinState,
                                    onApprovePayjoinProposal = { id ->
                                        requireSpendAuth { viewModel.approvePendingPayjoinProposal(id) }
                                    },
                                    onBroadcastPayjoinSenderFallback = { id ->
                                        if (payjoinState.activeSenderSession?.requiresSpendAuth == true) {
                                            requireSpendAuth { viewModel.broadcastPayjoinSenderFallback(id) }
                                        } else {
                                            viewModel.broadcastPayjoinSenderFallback(id)
                                        }
                                    },
                                    onCancelPayjoinSenderSession = { id ->
                                        viewModel.cancelPayjoinSenderSession(id)
                                    },
                                    onDismissPayjoinSenderSession = {
                                        viewModel.dismissPayjoinSession(PayjoinRole.SENDER)
                                    },
                                    onBroadcastPayjoinReceiverFallback = { id ->
                                        viewModel.broadcastPayjoinReceiverFallback(id)
                                    },
                                    onCancelPayjoinReceiverSession = { id ->
                                        viewModel.cancelPayjoinReceiverSession(id)
                                    },
                                    onConfirmPayjoinReceiverSpend = { id ->
                                        requireSpendAuth { viewModel.confirmPayjoinReceiverSpend(id) }
                                    },
                                    onDismissPayjoinReceiverSession = {
                                        viewModel.dismissPayjoinSession(PayjoinRole.RECEIVER)
                                    },
                                )
                            }
                        }
                    }
                    composable(Screen.Send.route) {
                        ObserveDerivedWalletSnapshots(viewModel, liquidViewModel)
                        val utxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                        val layer1SendDraft by viewModel.sendScreenDraft.collectAsStateWithLifecycle()
                        val dryRunResult by viewModel.dryRunResult.collectAsStateWithLifecycle()
                        val isDryRunInProgress by viewModel.isDryRunInProgress.collectAsStateWithLifecycle()
                        val sendRecipientIsSelfTransfer by viewModel.sendRecipientIsSelfTransfer.collectAsStateWithLifecycle()
                        val sendExternalOriginNotice by viewModel.sendExternalOriginNotice.collectAsStateWithLifecycle()
                        val layer2SendDraft by liquidViewModel.sendDraft.collectAsStateWithLifecycle()
                        val liquidSendState by liquidViewModel.sendState.collectAsStateWithLifecycle()
                        val liquidUtxos by liquidViewModel.allLiquidUtxos.collectAsStateWithLifecycle()

                        // Collect preSelectedUtxo directly here to ensure fresh value
                        val currentPreSelectedUtxo by viewModel.preSelectedUtxo.collectAsStateWithLifecycle()
                        val currentPreSelectedLiquidUtxo by liquidViewModel.preSelectedLiquidUtxo.collectAsStateWithLifecycle()

                        // Incremented each time a liquid UTXO is pre-selected, forces LiquidSendScreen re-creation
                        var liquidSendScreenKey by remember { mutableIntStateOf(0) }
                        LaunchedEffect(currentPreSelectedLiquidUtxo) {
                            if (currentPreSelectedLiquidUtxo != null) liquidSendScreenKey++
                        }

                        // Fetch fee estimates and price when entering Send screen
                        LaunchedEffect(Unit) {
                            viewModel.fetchFeeEstimates()
                            viewModel.fetchBtcPrice()
                        }

                        val handleLayer1RecipientInput: (String) -> Boolean = { input ->
                            if (!isLayer2Available || input.isBlank()) {
                                false
                            } else {
                                val resolution =
                                    resolveSendRoute(
                                        input = input,
                                        layer1UseSats = layer1Denomination == SecureStorage.DENOMINATION_SATS,
                                        layer2UseSats = layer2Denomination == SecureStorage.DENOMINATION_SATS,
                                        isLiquidAvailable = true,
                                    )
                                if (resolution.route == WalletLayer.LAYER2) {
                                    handleParsedSendInput(input)
                                    true
                                } else {
                                    false
                                }
                            }
                        }

                        if (isLayer2Available) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                LayerSwitcher(
                                    activeLayer = activeLayer,
                                    onLayerSelected = { layer ->
                                        liquidViewModel.setActiveLayer(layer, walletState.activeWallet?.id)
                                    },
                                    isSwapEnabled = swapEnabledForWallet,
                                    isLayer1Enabled = isLayer1EnabledForWallet,
                                    layer2Color = layer2Accent,
                                    layer2Label = layer2Label,
                                    centerMode = layerSwitcherCenterMode,
                                    onSwap = openLayer2Transfer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    key(activeWalletId, activeLayer, liquidSendScreenKey) {
                                        if (activeLayer == WalletLayer.LAYER2) {
                                            if (isLightningAvailable) {
                                                val lightningSendDraft by
                                                    lightningNodeViewModel.sendDraft.collectAsStateWithLifecycle()
                                                LightningNodeSendScreen(
                                                    sendState = lightningSendState,
                                                    sendDraft = lightningSendDraft,
                                                    isConnected = visibleLightningConnected,
                                                    isConnecting = visibleLightningConnecting,
                                                    connectionType = visibleLightningState.connectionType,
                                                    connectionTarget = visibleLightningState.displayTarget(),
                                                    availableBalanceSats = visibleLightningState.balanceSats,
                                                    denomination = layer2Denomination,
                                                    privacyMode = privacyMode,
                                                    btcPrice = btcPrice,
                                                    fiatCurrency = priceCurrency,
                                                    onUpdateDraft = { draft -> lightningNodeViewModel.setSendDraft(draft) },
                                                    onPrepareSend = { paymentRequest, amountSats, label ->
                                                        lightningNodeViewModel.prepareSend(
                                                            paymentRequest,
                                                            amountSats,
                                                            label = label,
                                                        )
                                                    },
                                                    onSendPrepared = {
                                                        requireSpendAuth { lightningNodeViewModel.sendPrepared() }
                                                    },
                                                    onUpdateMaxFeePercent = { percent ->
                                                        lightningNodeViewModel.updatePreparedMaxFeePercent(percent)
                                                    },
                                                    onResetSend = { lightningNodeViewModel.resetSendState() },
                                                    onToggleDenomination = toggleLayer2Denomination,
                                                    onOpenConnectionSettings = {
                                                        navController.navigate(
                                                            Screen.LightningNodeConnection.createRoute(
                                                                activeWalletObj?.id,
                                                            ),
                                                        )
                                                    },
                                                    externalOriginOrigin = sendExternalOriginNotice,
                                                    onClearExternalOriginNotice = { viewModel.setSendExternalOriginNotice(null) },
                                                    onPaymentComplete = {
                                                        navigateToBalanceAfterPayment { lightningNodeViewModel.refresh() }
                                                    },
                                                )
                                            } else if (isSparkAvailable) {
                                                val sparkSendDraft by
                                                    sparkViewModel.sendDraft.collectAsStateWithLifecycle()
                                                SparkSendScreen(
                                                    draft = sparkSendDraft,
                                                    sendState = sparkSendState,
                                                    denomination = layer2Denomination,
                                                    btcPrice = btcPrice,
                                                    fiatCurrency = priceCurrency,
                                                    privacyMode = privacyMode,
                                                    availableSats = visibleSparkState.balanceSats,
                                                    onUpdateDraft = { draft -> sparkViewModel.setSendDraft(draft) },
                                                    onLoadOnchainFeeQuotes = { paymentRequest, amountSats, useAllFunds ->
                                                        sparkViewModel.getOnchainFeeQuotes(paymentRequest, amountSats, useAllFunds)
                                                    },
                                                    onPrepareSend = { paymentRequest, amountSats, onchainFeeSpeed, useAllFunds, label ->
                                                        sparkViewModel.prepareSend(paymentRequest, amountSats, onchainFeeSpeed, useAllFunds, label)
                                                    },
                                                    onPrepareSendMany = { recipients, label ->
                                                        sparkViewModel.prepareSendMany(recipients, label)
                                                    },
                                                    onSendPrepared = {
                                                        requireSpendAuth { sparkViewModel.sendPrepared() }
                                                    },
                                                    onSendPreparedMany = {
                                                        requireSpendAuth { sparkViewModel.sendPreparedMany() }
                                                    },
                                                    onResetSend = { sparkViewModel.resetSendState() },
                                                    onToggleDenomination = toggleLayer2Denomination,
                                                    tokenBalances = visibleSparkState.tokenBalances,
                                                    onPrepareTokenSend = { paymentRequest, tokenIdentifier, tokenAmount, useAllFunds, label ->
                                                        sparkViewModel.prepareSend(
                                                            paymentRequest = paymentRequest,
                                                            amountSats = null,
                                                            useAllFunds = useAllFunds,
                                                            label = label,
                                                            tokenIdentifier = tokenIdentifier,
                                                            tokenAmount = tokenAmount,
                                                        )
                                                    },
                                                    externalOriginOrigin = sendExternalOriginNotice,
                                                    onClearExternalOriginNotice = { viewModel.setSendExternalOriginNotice(null) },
                                                    onPaymentComplete = {
                                                        navigateToBalanceAfterPayment { sparkViewModel.refresh() }
                                                    },
                                                )
                                            } else if (isArkAvailable) {
                                                val arkSendDraft by
                                                    arkViewModel.sendDraft.collectAsStateWithLifecycle()
                                                ArkSendScreen(
                                                    draft = arkSendDraft,
                                                    sendState = arkSendState,
                                                    denomination = layer2Denomination,
                                                    btcPrice = btcPrice,
                                                    fiatCurrency = priceCurrency,
                                                    privacyMode = privacyMode,
                                                    availableSats = visibleArkState.spendableSats,
                                                    onUpdateDraft = { draft -> arkViewModel.setSendDraft(draft) },
                                                    onPrepareSend = { destination, amountSats, useAllFunds, label ->
                                                        arkViewModel.prepareSend(
                                                            destination = destination,
                                                            amountSats = amountSats,
                                                            useAllFunds = useAllFunds,
                                                            label = label,
                                                        )
                                                    },
                                                    onPrepareSendMany = { recipients, label ->
                                                        arkViewModel.prepareSendMany(recipients, label)
                                                    },
                                                    onSendPrepared = {
                                                        requireSpendAuth { arkViewModel.sendPrepared() }
                                                    },
                                                    onSendPreparedMany = {
                                                        requireSpendAuth { arkViewModel.sendPreparedMany() }
                                                    },
                                                    onResetSend = { arkViewModel.resetSendState() },
                                                     onCancelPrepare = { arkViewModel.cancelPrepareSend() },
                                                    onToggleDenomination = toggleLayer2Denomination,
                                                    externalOriginOrigin = sendExternalOriginNotice,
                                                    onClearExternalOriginNotice = { viewModel.setSendExternalOriginNotice(null) },
                                                    onPaymentComplete = {
                                                        navigateToBalanceAfterPayment { arkViewModel.refresh() }
                                                    },
                                                )
                                            } else {
                                                LiquidSendScreen(
                                                denomination = layer2Denomination,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                privacyMode = privacyMode,
                                                isLiquidWatchOnly = walletState.activeWallet?.let {
                                                    liquidViewModel.isLiquidWatchOnly(it.id)
                                                } == true,
                                                liquidState = visibleLiquidState,
                                                 liquidUtxos = liquidUtxos,
                                                 spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                                  requireCoinControl = viewModel.getRequireCoinControl(),
                                                  dateFormat = balanceDateFormat,
                                                  draft = layer2SendDraft,
                                                liquidSendState = liquidSendState,
                                                onUpdateDraft = { draft -> liquidViewModel.updateSendDraft(draft) },
                                                onPreviewLiquidSend = { address, amountSats, feeRate, selectedUtxos, isMaxSend, label ->
                                                    liquidViewModel.previewLiquidSend(
                                                        address = address,
                                                        amountSats = amountSats,
                                                        feeRate = feeRate,
                                                        selectedUtxos = selectedUtxos,
                                                        isMaxSend = isMaxSend,
                                                        label = label,
                                                    )
                                                },
                                                onPreviewLiquidSendMulti = { recipients, feeRate, selectedUtxos, label ->
                                                    liquidViewModel.previewLiquidSendMulti(
                                                        recipients = recipients,
                                                        feeRate = feeRate,
                                                        selectedUtxos = selectedUtxos,
                                                        label = label,
                                                    )
                                                },
                                                onSignLiquidSend = {
                                                    requireSpendAuth {
                                                        liquidViewModel.signLiquidSend()
                                                    }
                                                },
                                                onBroadcastSignedLiquidSend = {
                                                    liquidViewModel.broadcastSignedLiquidSend()
                                                },
                                                onClearSignedLiquidSend = {
                                                    liquidViewModel.clearSignedLiquidSend()
                                                },
                                                onCreatePset = { address, amountSats, feeRate, selectedUtxos, isMaxSend, label ->
                                                    liquidViewModel.createUnsignedPset(
                                                        address = address,
                                                        amountSats = amountSats,
                                                        feeRateSatPerVb = feeRate,
                                                        selectedUtxos = selectedUtxos,
                                                        isMaxSend = isMaxSend,
                                                        label = label,
                                                    )
                                                },
                                                onPreviewAssetSend = { address, amount, assetId, feeRate, selectedUtxos, label ->
                                                    liquidViewModel.previewAssetSend(
                                                        address = address,
                                                        amount = amount,
                                                        assetId = assetId,
                                                        feeRate = feeRate,
                                                        selectedUtxos = selectedUtxos,
                                                        label = label,
                                                    )
                                                },
                                                onCreateAssetPset = { address, amount, assetId, feeRate, selectedUtxos, label ->
                                                    liquidViewModel.createUnsignedAssetPset(
                                                        address = address,
                                                        amount = amount,
                                                        assetId = assetId,
                                                        feeRate = feeRate,
                                                        selectedUtxos = selectedUtxos,
                                                        label = label,
                                                    )
                                                },
                                                preSelectedUtxo = currentPreSelectedLiquidUtxo,
                                                onClearPreSelectedUtxo = { liquidViewModel.clearPreSelectedLiquidUtxo() },
                                                onClearDraft = { liquidViewModel.clearSendDraft() },
                                                onResetSend = { liquidViewModel.resetSendState() },
                                                onToggleDenomination = toggleLayer2Denomination,
                                                externalOriginOrigin = sendExternalOriginNotice,
                                                onClearExternalOriginNotice = { viewModel.setSendExternalOriginNotice(null) },
                                                onPaymentComplete = {
                                                    navigateToBalanceAfterPayment { liquidViewModel.syncLiquidWallet() }
                                                },
                                            )
                                            }
                                        } else if (isLightningAvailable) {
                                            val lightningOnchainSendState by
                                                lightningNodeViewModel.onchainSendState.collectAsStateWithLifecycle()
                                            val lightningPreSelectedUtxo by
                                                lightningNodeViewModel.preSelectedOnchainUtxo
                                                    .collectAsStateWithLifecycle()
                                            LightningNodeOnchainSendScreen(
                                                state = lightningOnchainState,
                                                sendState = lightningOnchainSendState,
                                                denomination = layer1Denomination,
                                                feeEstimationState = feeEstimationState,
                                                minFeeRate = lightningMinFeeRate,
                                                btcPrice = btcPrice,
                                                fiatCurrency = priceCurrency,
                                                privacyMode = privacyMode,
                                                 preSelectedUtxo = lightningPreSelectedUtxo,
                                                  spendUnconfirmed = true,
                                                  requireCoinControl = viewModel.getRequireCoinControl(),
                                                  dateFormat = balanceDateFormat,
                                                  isNodeConnected = visibleLightningConnected,
                                                isNodeConnecting = visibleLightningConnecting,
                                                connectionTarget = visibleLightningState.displayTarget(),
                                                onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                                                onClearPreSelectedUtxo = {
                                                    lightningNodeViewModel.clearPreSelectedOnchainUtxo()
                                                },
                                                onSend = {
                                                        address,
                                                        amountSats,
                                                        satPerVbyte,
                                                        sendAll,
                                                        label,
                                                        selectedOutpoints,
                                                    ->
                                                    requireSpendAuth {
                                                        lightningNodeViewModel.sendOnchain(
                                                            address = address,
                                                            amountSats = amountSats,
                                                            satPerVbyte = satPerVbyte,
                                                            sendAll = sendAll,
                                                            label = label,
                                                            selectedOutpoints = selectedOutpoints,
                                                            spendUnconfirmed = true,
                                                        )
                                                    }
                                                },
                                                onSendMany = {
                                                        addrToAmount,
                                                        satPerVbyte,
                                                        label,
                                                        selectedOutpoints,
                                                    ->
                                                    requireSpendAuth {
                                                        lightningNodeViewModel.sendOnchainMany(
                                                            addrToAmountSats = addrToAmount,
                                                            satPerVbyte = satPerVbyte,
                                                            label = label,
                                                            selectedOutpoints = selectedOutpoints,
                                                            spendUnconfirmed = true,
                                                        )
                                                    }
                                                },
                                                onResetSend = {
                                                    lightningNodeViewModel.resetOnchainSendState()
                                                },
                                                onToggleDenomination = toggleLayer1Denomination,
                                                onPaymentComplete = {
                                                    navigateToBalanceAfterPayment { lightningNodeViewModel.refresh() }
                                                },
                                            )
                                        } else {
                                            SendScreen(
                                                walletState = walletState,
                                                uiState = uiState,
                                                denomination = layer1Denomination,
                                                utxos = utxos,
                                                feeEstimationState = feeEstimationState,
                                                minFeeRate = minFeeRate,
                                                 preSelectedUtxo = currentPreSelectedUtxo,
                                                  spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                                  requireCoinControl = viewModel.getRequireCoinControl(),
                                                  dateFormat = balanceDateFormat,
                                                  btcPrice = btcPrice,
                                                  fiatCurrency = priceCurrency,
                                                  privacyMode = privacyMode,
                                                  isWatchOnly =
                                                      walletState.activeWallet?.isWatchOnly == true ||
                                                          walletState.activeWallet?.policyType == WalletPolicyType.MULTISIG,
                                                  draft = layer1SendDraft,
                                                  dryRunResult = dryRunResult,
                                                  isDryRunInProgress = isDryRunInProgress,
                                                  isRecipientSelfTransfer = sendRecipientIsSelfTransfer,
                                                  onEstimateFee = { address, amount, feeRate, selectedUtxos, isMaxSend, excludeSp ->
                                                      viewModel.estimateFee(
                                                          address,
                                                          amount,
                                                          feeRate,
                                                          selectedUtxos,
                                                          isMaxSend,
                                                          excludeSilentPaymentUtxos = excludeSp,
                                                      )
                                                  },
                                                onEstimateFeeMulti = { recipients, feeRate, selectedUtxos ->
                                                    viewModel.estimateFeeMulti(recipients, feeRate, selectedUtxos)
                                                },
                                                onClearDryRun = { viewModel.clearDryRunResult() },
                                                onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                                                onClearPreSelectedUtxo = { viewModel.clearPreSelectedUtxo() },
                                                onUpdateDraft = { draft -> viewModel.updateSendScreenDraft(draft) },
                                                onCheckSelfTransferAddress = { address ->
                                                    viewModel.checkSendRecipientIsSelfTransfer(address)
                                                },
                                                onHandleScannedInput = { code ->
                                                    handleParsedSendInput(code)
                                                    true
                                                },
                                                onHandleRecipientInput = handleLayer1RecipientInput,
                                                sendSigningState = sendSigningState,
                                                onSignSend = { address, amount, feeRate, selectedUtxos, precomputedFeeSats, excludeSp ->
                                                    requireSpendAuth {
                                                        viewModel.signBitcoinSend(
                                                            address,
                                                            amount,
                                                            feeRate,
                                                            selectedUtxos,
                                                            precomputedFeeSats,
                                                            excludeSilentPaymentUtxos = excludeSp,
                                                        )
                                                    }
                                                },
                                                onSignSendMulti = { recipients, feeRate, selectedUtxos, precomputedFeeSats ->
                                                    requireSpendAuth {
                                                        viewModel.signBitcoinSendMulti(
                                                            recipients,
                                                            feeRate,
                                                            selectedUtxos,
                                                            precomputedFeeSats,
                                                        )
                                                    }
                                                },
                                                onBroadcastSignedSend = { label ->
                                                    viewModel.broadcastSignedBitcoinSend(label)
                                                },
                                                onClearSignedSend = { viewModel.clearSignedBitcoinSend() },
                                                onExportUnsigned = { address, amount, feeRate, selectedUtxos, excludeSp ->
                                                    viewModel.buildUnsignedBitcoinSend(
                                                        address,
                                                        amount,
                                                        feeRate,
                                                        selectedUtxos,
                                                        excludeSilentPaymentUtxos = excludeSp,
                                                    )
                                                },
                                                onExportUnsignedMulti = { recipients, feeRate, selectedUtxos ->
                                                    viewModel.buildUnsignedBitcoinSendMulti(
                                                        recipients,
                                                        feeRate,
                                                        selectedUtxos,
                                                    )
                                                },
                                            onCreatePsbt = {
                                                    address,
                                                    amount,
                                                    feeRate,
                                                    selectedUtxos,
                                                    label,
                                                    isMaxSend,
                                                    precomputedFeeSats,
                                                ->
                                                viewModel.createPsbt(
                                                    address,
                                                    amount,
                                                    feeRate,
                                                    selectedUtxos,
                                                    label,
                                                    isMaxSend,
                                                    precomputedFeeSats,
                                                )
                                            },
                                            onCreatePsbtMulti = { recipients, feeRate, selectedUtxos, label, precomputedFeeSats ->
                                                viewModel.createPsbtMulti(recipients, feeRate, selectedUtxos, label, precomputedFeeSats)
                                            },
                                            onNavigateToSign = {
                                                navController.navigate(Screen.SignTransaction.route)
                                            },
                                            onSendComplete = {
                                                navigateToBalanceAfterPayment { }
                                            },
                                            onToggleDenomination = toggleLayer1Denomination,
                                            externalOriginOrigin = sendExternalOriginNotice,
                                            onClearExternalOriginNotice = { viewModel.setSendExternalOriginNotice(null) },
                                            payjoinEnabled = viewModel.isPayjoinEnabled(),
                                            payjoinState = payjoinState,
                                            onStartPayjoinSend = { rawUri, feeRate, label, payjoinRequired, onStarted ->
                                                viewModel.startPayjoinSend(
                                                    rawBip21Uri = rawUri,
                                                    feeRate = feeRate,
                                                    label = label,
                                                    payjoinRequired = payjoinRequired,
                                                    onStarted = onStarted,
                                                )
                                            },
                                            onApprovePayjoinProposal = { id ->
                                                requireSpendAuth { viewModel.approvePendingPayjoinProposal(id) }
                                            },
                                            onBroadcastPayjoinFallback = { id ->
                                                if (payjoinState.activeSenderSession?.requiresSpendAuth == true) {
                                                    requireSpendAuth { viewModel.broadcastPayjoinSenderFallback(id) }
                                                } else {
                                                    viewModel.broadcastPayjoinSenderFallback(id)
                                                }
                                            },
                                            onCancelPayjoinSession = { id ->
                                                viewModel.cancelPayjoinSenderSession(id)
                                            },
                                            onDismissPayjoinSession = {
                                                viewModel.dismissPayjoinSession(PayjoinRole.SENDER)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        } else {
                            Box(modifier = Modifier.fillMaxSize().padding(top = 10.dp)) {
                                SendScreen(
                                    walletState = walletState,
                                    uiState = uiState,
                                    denomination = layer1Denomination,
                                    utxos = utxos,
                                    feeEstimationState = feeEstimationState,
                                    minFeeRate = minFeeRate,
                                    preSelectedUtxo = currentPreSelectedUtxo,
                                    spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                    requireCoinControl = viewModel.getRequireCoinControl(),
                                    dateFormat = balanceDateFormat,
                                    btcPrice = btcPrice,
                                    fiatCurrency = priceCurrency,
                                    privacyMode = privacyMode,
                                    isWatchOnly =
                                        walletState.activeWallet?.isWatchOnly == true ||
                                            walletState.activeWallet?.policyType == WalletPolicyType.MULTISIG,
                                    draft = layer1SendDraft,
                                    dryRunResult = dryRunResult,
                                    isDryRunInProgress = isDryRunInProgress,
                                    isRecipientSelfTransfer = sendRecipientIsSelfTransfer,
                                    onEstimateFee = { address, amount, feeRate, selectedUtxos, isMaxSend, excludeSp ->
                                        viewModel.estimateFee(
                                            address,
                                            amount,
                                            feeRate,
                                            selectedUtxos,
                                            isMaxSend,
                                            excludeSilentPaymentUtxos = excludeSp,
                                        )
                                    },
                                    onEstimateFeeMulti = { recipients, feeRate, selectedUtxos ->
                                        viewModel.estimateFeeMulti(recipients, feeRate, selectedUtxos)
                                    },
                                    onClearDryRun = { viewModel.clearDryRunResult() },
                                    onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                                    onClearPreSelectedUtxo = { viewModel.clearPreSelectedUtxo() },
                                    onUpdateDraft = { draft -> viewModel.updateSendScreenDraft(draft) },
                                    onCheckSelfTransferAddress = { address ->
                                        viewModel.checkSendRecipientIsSelfTransfer(address)
                                    },
                                    onHandleScannedInput = { code ->
                                        handleParsedSendInput(code)
                                        true
                                    },
                                    onHandleRecipientInput = handleLayer1RecipientInput,
                                    sendSigningState = sendSigningState,
                                    onSignSend = { address, amount, feeRate, selectedUtxos, precomputedFeeSats, excludeSp ->
                                        requireSpendAuth {
                                            viewModel.signBitcoinSend(
                                                address,
                                                amount,
                                                feeRate,
                                                selectedUtxos,
                                                precomputedFeeSats,
                                                excludeSilentPaymentUtxos = excludeSp,
                                            )
                                        }
                                    },
                                    onSignSendMulti = { recipients, feeRate, selectedUtxos, precomputedFeeSats ->
                                        requireSpendAuth {
                                            viewModel.signBitcoinSendMulti(
                                                recipients,
                                                feeRate,
                                                selectedUtxos,
                                                precomputedFeeSats,
                                            )
                                        }
                                    },
                                    onBroadcastSignedSend = { label ->
                                        viewModel.broadcastSignedBitcoinSend(label)
                                    },
                                    onClearSignedSend = { viewModel.clearSignedBitcoinSend() },
                                    onExportUnsigned = { address, amount, feeRate, selectedUtxos, excludeSp ->
                                        viewModel.buildUnsignedBitcoinSend(
                                            address,
                                            amount,
                                            feeRate,
                                            selectedUtxos,
                                            excludeSilentPaymentUtxos = excludeSp,
                                        )
                                    },
                                    onExportUnsignedMulti = { recipients, feeRate, selectedUtxos ->
                                        viewModel.buildUnsignedBitcoinSendMulti(
                                            recipients,
                                            feeRate,
                                            selectedUtxos,
                                        )
                                    },
                                    onCreatePsbt = {
                                            address,
                                            amount,
                                            feeRate,
                                            selectedUtxos,
                                            label,
                                            isMaxSend,
                                            precomputedFeeSats,
                                        ->
                                        viewModel.createPsbt(
                                            address,
                                            amount,
                                            feeRate,
                                            selectedUtxos,
                                            label,
                                            isMaxSend,
                                            precomputedFeeSats,
                                        )
                                    },
                                    onCreatePsbtMulti = { recipients, feeRate, selectedUtxos, label, precomputedFeeSats ->
                                        viewModel.createPsbtMulti(recipients, feeRate, selectedUtxos, label, precomputedFeeSats)
                                    },
                                    onNavigateToSign = {
                                        navController.navigate(Screen.SignTransaction.route)
                                    },
                                    onSendComplete = {
                                        navigateToBalanceAfterPayment { }
                                    },
                                    onToggleDenomination = toggleLayer1Denomination,
                                    externalOriginOrigin = sendExternalOriginNotice,
                                    onClearExternalOriginNotice = { viewModel.setSendExternalOriginNotice(null) },
                                    payjoinEnabled = viewModel.isPayjoinEnabled(),
                                    payjoinState = payjoinState,
                                    onStartPayjoinSend = { rawUri, feeRate, label, payjoinRequired, onStarted ->
                                        viewModel.startPayjoinSend(
                                            rawBip21Uri = rawUri,
                                            feeRate = feeRate,
                                            label = label,
                                            payjoinRequired = payjoinRequired,
                                            onStarted = onStarted,
                                        )
                                    },
                                    onApprovePayjoinProposal = { id ->
                                        requireSpendAuth { viewModel.approvePendingPayjoinProposal(id) }
                                    },
                                    onBroadcastPayjoinFallback = { id ->
                                        if (payjoinState.activeSenderSession?.requiresSpendAuth == true) {
                                            requireSpendAuth { viewModel.broadcastPayjoinSenderFallback(id) }
                                        } else {
                                            viewModel.broadcastPayjoinSenderFallback(id)
                                        }
                                    },
                                    onCancelPayjoinSession = { id ->
                                        viewModel.cancelPayjoinSenderSession(id)
                                    },
                                    onDismissPayjoinSession = {
                                        viewModel.dismissPayjoinSession(PayjoinRole.SENDER)
                                    },
                                )
                            }
                        }
                    }
                    composable(
                        route = Screen.ManageWallets.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        // Held key material is app-level state (it has to survive the
                        // auth gate), so drop it when this destination is torn down.
                        DisposableEffect(Unit) {
                            onDispose { keyMaterialToShow = null }
                        }
                        ManageWalletsScreen(
                            wallets = wallets,
                            dateFormat = balanceDateFormat,
                            onBack = { navController.popBackStack() },
                            onImportWallet = { navController.navigate(Screen.ImportWallet.route) },
                            onGenerateWallet = { navController.navigate(Screen.GenerateWallet.route) },
                            onEditLightningNodeConnection = { walletId ->
                                navController.navigate(
                                    Screen.LightningNodeConnection.createRoute(walletId),
                                ) {
                                    launchSingleTop = true
                                }
                            },
                            onViewWallet = { wallet ->
                                requireSensitiveAuth {
                                    val keyMaterial = viewModel.getKeyMaterial(wallet.id)
                                    val liquidDescriptor = viewModel.getLiquidDescriptor(wallet.id)
                                    val info =
                                        if (keyMaterial == null && liquidDescriptor == null) {
                                            null
                                        } else {
                                            KeyMaterialInfo(
                                                walletName = wallet.name,
                                                mnemonic = keyMaterial?.mnemonic,
                                                extendedPublicKey = keyMaterial?.extendedPublicKey,
                                                isWatchOnly = keyMaterial?.isWatchOnly ?: wallet.isWatchOnly,
                                                masterFingerprint = wallet.masterFingerprint,
                                                privateKey = keyMaterial?.privateKey,
                                                extendedPrivateKey = keyMaterial?.extendedPrivateKey,
                                                watchAddress = keyMaterial?.watchAddress,
                                                liquidDescriptor = liquidDescriptor,
                                                multisigConfig = keyMaterial?.multisigConfig,
                                                localCosignerKeyMaterial = keyMaterial?.localCosignerKeyMaterial,
                                            )
                                        }
                                    if (info == null) {
                                        // Never silently swallow - the user authenticated
                                        // and expects to see the key material.
                                        scope.launch {
                                            snackbarHostState.showSnackbar(keyMaterialUnavailableMessage)
                                        }
                                    } else {
                                        keyMaterialToShow = info
                                    }
                                }
                            },
                            keyMaterialInfo = keyMaterialToShow,
                            onDismissKeyMaterial = { keyMaterialToShow = null },
                            onDeleteWallet = { wallet ->
                                scope.launch {
                                    // L2 data first so a crash cannot orphan bark dirs without metadata.
                                    liquidViewModel.deleteWalletData(wallet.id)
                                    sparkViewModel.deleteWalletData(wallet.id)
                                    arkViewModel.deleteWalletData(wallet.id)
                                    lightningNodeViewModel.deleteWalletData(wallet.id)
                                    viewModel.deleteWallet(wallet.id)
                                }
                            },
                            arkDeleteRiskForWallet = { walletId ->
                                // Always assess - a disabled-Ark wallet can still hold
                                // VTXOs / a session DB (assessDeleteRisk detects
                                // hasSessionDb), and deleting with a generic prompt
                                // would silently strand funds.
                                val risk = arkViewModel.assessDeleteRisk(walletId)
                                    github.aeonbtc.ibiswallet.ui.screens.ArkDeleteRiskUi(
                                        hasActivity = risk.hasActivity,
                                        blocksDelete = risk.blocksDelete,
                                        warnsDelete = risk.warnsDelete,
                                        isOffchainOnly = risk.isOffchainOnly,
                                    )
                            },
                            onSelectWallet = { wallet ->
                                requestWalletSelection(wallet.id, navigateToBalance = true)
                            },
                            onOpenSignMessage = { walletId ->
                                navController.navigate(Screen.SignMessage.createRoute(walletId))
                            },
                            onExportBip329Labels = { walletId, uri, labelScope ->
                                scope.launch {
                                    try {
                                        val content =
                                            when (labelScope) {
                                                Bip329LabelScope.BITCOIN ->
                                                    viewModel.getBitcoinBip329LabelsContent(walletId)
                                                Bip329LabelScope.LIQUID ->
                                                    liquidViewModel.getLiquidBip329LabelsContent(walletId)
                                                Bip329LabelScope.SPARK ->
                                                    sparkViewModel.getSparkBip329LabelsContent(walletId)
                                                Bip329LabelScope.ARK ->
                                                    arkViewModel.getArkBip329LabelsContent(walletId)
                                                Bip329LabelScope.BOTH ->
                                                    listOf(
                                                        viewModel.getBitcoinBip329LabelsContent(
                                                            walletId,
                                                            includeNetworkTag = true,
                                                        ),
                                                        liquidViewModel.getLiquidBip329LabelsContent(walletId),
                                                        sparkViewModel.getSparkBip329LabelsContent(walletId),
                                                        arkViewModel.getArkBip329LabelsContent(walletId),
                                                    ).filter { it.isNotBlank() }.joinToString("\n")
                                            }
                                        if (content.isBlank()) {
                                            snackbarHostState.showSnackbar(bip329ExportEmptyMessage)
                                            return@launch
                                        }

                                        withContext(Dispatchers.IO) {
                                            context.contentResolver.openOutputStream(uri)?.use { stream ->
                                                stream.write(content.toByteArray(Charsets.UTF_8))
                                            } ?: throw IllegalStateException("Could not open output stream")
                                        }

                                        snackbarHostState.showSnackbar(bip329ExportSuccessMessage)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        snackbarHostState.showSnackbar(bip329ExportErrorMessage)
                                    }
                                }
                            },
                            onImportBip329Labels = { walletId, uri, labelScope ->
                                scope.launch {
                                    try {
                                        val content =
                                            withContext(Dispatchers.IO) {
                                                context.contentResolver.openInputStream(uri)?.use {
                                                    it.readBytesWithLimit(InputLimits.BACKUP_FILE_BYTES).toString(Charsets.UTF_8)
                                                } ?: throw IllegalStateException("Could not read file")
                                            }
                                        val imported =
                                            when (labelScope) {
                                                Bip329LabelScope.BITCOIN ->
                                                    viewModel.importBitcoinBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.BITCOIN,
                                                    )
                                                Bip329LabelScope.LIQUID ->
                                                    liquidViewModel.importLiquidBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.LIQUID,
                                                    )
                                                Bip329LabelScope.SPARK ->
                                                    sparkViewModel.importSparkBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.SPARK,
                                                    )
                                                Bip329LabelScope.ARK ->
                                                    arkViewModel.importArkBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.ARK,
                                                    )
                                                Bip329LabelScope.BOTH ->
                                                    viewModel.importBitcoinBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.BOTH,
                                                    ) +
                                                        liquidViewModel.importLiquidBip329LabelsFromContent(
                                                            walletId,
                                                            content,
                                                            Bip329LabelScope.BOTH,
                                                        ) +
                                                        sparkViewModel.importSparkBip329LabelsFromContent(
                                                            walletId,
                                                            content,
                                                            Bip329LabelScope.BOTH,
                                                        ) +
                                                        arkViewModel.importArkBip329LabelsFromContent(
                                                            walletId,
                                                            content,
                                                            Bip329LabelScope.BOTH,
                                                        )
                                            }
                                        if (imported == 0) {
                                            snackbarHostState.showSnackbar(bip329ImportEmptyMessage)
                                            return@launch
                                        }
                                        snackbarHostState.showSnackbar(bip329ImportSuccessMessage)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        snackbarHostState.showSnackbar(bip329ImportErrorMessage)
                                    }
                                }
                            },
                            onImportBip329LabelsFromContent = { walletId, content, labelScope ->
                                scope.launch {
                                    try {
                                        val imported =
                                            when (labelScope) {
                                                Bip329LabelScope.BITCOIN ->
                                                    viewModel.importBitcoinBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.BITCOIN,
                                                    )
                                                Bip329LabelScope.LIQUID ->
                                                    liquidViewModel.importLiquidBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.LIQUID,
                                                    )
                                                Bip329LabelScope.SPARK ->
                                                    sparkViewModel.importSparkBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.SPARK,
                                                    )
                                                Bip329LabelScope.ARK ->
                                                    arkViewModel.importArkBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.ARK,
                                                    )
                                                Bip329LabelScope.BOTH ->
                                                    viewModel.importBitcoinBip329LabelsFromContent(
                                                        walletId,
                                                        content,
                                                        Bip329LabelScope.BOTH,
                                                    ) +
                                                        liquidViewModel.importLiquidBip329LabelsFromContent(
                                                            walletId,
                                                            content,
                                                            Bip329LabelScope.BOTH,
                                                        ) +
                                                        sparkViewModel.importSparkBip329LabelsFromContent(
                                                            walletId,
                                                            content,
                                                            Bip329LabelScope.BOTH,
                                                        ) +
                                                        arkViewModel.importArkBip329LabelsFromContent(
                                                            walletId,
                                                            content,
                                                            Bip329LabelScope.BOTH,
                                                        )
                                            }
                                        if (imported == 0) {
                                            snackbarHostState.showSnackbar(bip329ImportEmptyMessage)
                                            return@launch
                                        }
                                        snackbarHostState.showSnackbar(bip329ImportSuccessMessage)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        snackbarHostState.showSnackbar(bip329ImportErrorMessage)
                                    }
                                }
                            },
                            onGetBip329LabelsContent = { walletId, labelScope ->
                                when (labelScope) {
                                    Bip329LabelScope.BITCOIN ->
                                        viewModel.getBitcoinBip329LabelsContent(walletId)
                                    Bip329LabelScope.LIQUID ->
                                        liquidViewModel.getLiquidBip329LabelsContent(walletId)
                                    Bip329LabelScope.SPARK ->
                                        sparkViewModel.getSparkBip329LabelsContent(walletId)
                                    Bip329LabelScope.ARK ->
                                        arkViewModel.getArkBip329LabelsContent(walletId)
                                    Bip329LabelScope.BOTH ->
                                        listOf(
                                            viewModel.getBitcoinBip329LabelsContent(
                                                walletId,
                                                includeNetworkTag = true,
                                            ),
                                            liquidViewModel.getLiquidBip329LabelsContent(walletId),
                                            sparkViewModel.getSparkBip329LabelsContent(walletId),
                                            arkViewModel.getArkBip329LabelsContent(walletId),
                                        ).filter { it.isNotBlank() }.joinToString("\n")
                                }
                            },
                            onGetLabelCounts = { walletId ->
                                val (bitcoinAddressCount, bitcoinTransactionCount) = viewModel.getLabelCounts(walletId)
                                val (liquidAddressCount, liquidTransactionCount) =
                                    liquidViewModel.getLiquidLabelCounts(walletId)
                                val sparkLabels = sparkViewModel.getSparkLabelCounts(walletId)
                                val arkLabels = arkViewModel.getArkLabelCounts(walletId)
                                Bip329LabelCounts(
                                    bitcoinAddressCount = bitcoinAddressCount,
                                    bitcoinTransactionCount = bitcoinTransactionCount,
                                    liquidAddressCount = liquidAddressCount,
                                    liquidTransactionCount = liquidTransactionCount,
                                    sparkAddressCount = sparkLabels.first,
                                    sparkTransactionCount = sparkLabels.second,
                                    arkAddressCount = arkLabels.first,
                                    arkTransactionCount = arkLabels.second,
                                )
                            },
                            onEditWallet = { walletId, newName, newGapLimit, newFingerprint, newDerivationPath, newAddressType ->
                                viewModel.editWallet(
                                    walletId,
                                    newName,
                                    newGapLimit,
                                    newFingerprint,
                                    newDerivationPath,
                                    newAddressType,
                                )
                            },
                            onReorderWallets = { orderedIds ->
                                viewModel.reorderWallets(orderedIds)
                            },
                            isSilentPaymentEnabled = { walletId ->
                                viewModel.canReceiveSilentPaymentsForWallet(walletId) &&
                                    viewModel.isSilentPaymentEnabledForWallet(walletId)
                            },
                            getSilentPaymentScanStartHeight = { walletId ->
                                viewModel.getSilentPaymentScanStartHeightForWallet(walletId)
                            },
                            spScanTipHeight = viewModel.getSpScanTipHeight(),
                            spScanMinHeight = viewModel.getSpScanStartMinHeight(),
                            onSetSilentPaymentScanStartHeight = { walletId, height ->
                                viewModel.setSilentPaymentScanStartHeightForWallet(walletId, height)
                            },
                            getWalletBirthdayHeight = { walletId ->
                                viewModel.getWalletBirthdayHeight(walletId)
                            },
                            onSetWalletBirthdayHeight = { walletId, height ->
                                viewModel.setWalletBirthdayHeight(walletId, height)
                            },
                            onFullSync = { wallet ->
                                if (liquidViewModel.isLiquidEnabledForWallet(wallet.id)) {
                                    liquidViewModel.requestFullSync(wallet.id)
                                }
                                if (sparkViewModel.isSparkEnabledForWallet(wallet.id)) {
                                    sparkViewModel.syncWallet(wallet.id)
                                }
                                // Ark holds a single native session for the selected wallet only -
                                // never pull a background wallet in (it would evict the active one).
                                if (
                                    wallet.id == walletState.activeWallet?.id &&
                                    arkViewModel.isArkEnabledForWallet(wallet.id)
                                ) {
                                    arkViewModel.refresh()
                                }
                                if (!wallet.isLiquidWatchOnly && !wallet.isLightningNode) {
                                    viewModel.fullSync(wallet.id)
                                }
                            },
                            syncingWalletId = syncingWalletId,
                            // Layer 2
                            layer2Enabled = isAnyLayer2Enabled,
                            liquidLayer2Enabled = isLayer2Enabled,
                            sparkLayer2Enabled = isSparkLayer2Enabled,
                            arkLayer2Enabled = isArkLayer2Enabled,
                            lightningNodeLayer2Enabled = isLightningNodeLayer2Enabled,
                            isLiquidEnabledForWallet = { walletId ->
                                // Read from the reactive map (triggers recomposition on change)
                                liquidEnabledWallets[walletId]
                                    ?: liquidViewModel.isLiquidEnabledForWallet(walletId)
                            },
                            isSparkEnabledForWallet = { walletId ->
                                sparkEnabledWallets[walletId]
                                    ?: sparkViewModel.isSparkEnabledForWallet(walletId)
                            },
                            isArkEnabledForWallet = { walletId ->
                                arkEnabledWallets[walletId]
                                    ?: arkViewModel.isArkEnabledForWallet(walletId)
                            },
                            isLightningNodeEnabledForWallet = { walletId ->
                                lightningEnabledWallets[walletId]
                                    ?: lightningNodeViewModel.isLightningNodeEnabledForWallet(walletId)
                            },
                            onSetLiquidEnabledForWallet = { walletId, enabled ->
                                liquidViewModel.setLiquidEnabledForWallet(walletId, enabled)
                                if (enabled) {
                                    sparkViewModel.setSparkEnabledForWallet(walletId, false)
                                    arkViewModel.setArkEnabledForWallet(walletId, false)
                                    lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, false)
                                }
                                if (walletId == walletState.activeWallet?.id) {
                                    if (enabled) {
                                        liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                        liquidViewModel.loadLiquidWallet(walletId)
                                        sparkViewModel.unloadSparkWallet()
                                        arkViewModel.unloadArkWallet()
                                        lightningNodeViewModel.unloadLightningWallet()
                                    } else {
                                        liquidViewModel.unloadLiquidWallet()
                                    }
                                }
                            },
                            onSetSparkEnabledForWallet = { walletId, enabled ->
                                sparkViewModel.setSparkEnabledForWallet(walletId, enabled)
                                if (enabled) {
                                    liquidViewModel.setLiquidEnabledForWallet(walletId, false)
                                    arkViewModel.setArkEnabledForWallet(walletId, false)
                                    lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, false)
                                }
                                if (walletId == walletState.activeWallet?.id) {
                                    if (enabled) {
                                        liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                        liquidViewModel.unloadLiquidWallet()
                                        arkViewModel.unloadArkWallet()
                                        lightningNodeViewModel.unloadLightningWallet()
                                        sparkViewModel.loadSparkWallet(walletId)
                                    } else {
                                        sparkViewModel.unloadSparkWallet()
                                    }
                                }
                            },
                            onSetArkEnabledForWallet = { walletId, enabled ->
                                arkViewModel.setArkEnabledForWallet(walletId, enabled)
                                if (enabled) {
                                    liquidViewModel.setLiquidEnabledForWallet(walletId, false)
                                    sparkViewModel.setSparkEnabledForWallet(walletId, false)
                                    lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, false)
                                }
                                if (walletId == walletState.activeWallet?.id) {
                                    if (enabled) {
                                        liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                        liquidViewModel.unloadLiquidWallet()
                                        sparkViewModel.unloadSparkWallet()
                                        lightningNodeViewModel.unloadLightningWallet()
                                    } else {
                                        arkViewModel.unloadArkWallet()
                                    }
                                }
                            },
                            onSetLightningNodeEnabledForWallet = { walletId, enabled ->
                                lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, enabled)
                                if (enabled) {
                                    liquidViewModel.setLiquidEnabledForWallet(walletId, false)
                                    sparkViewModel.setSparkEnabledForWallet(walletId, false)
                                    arkViewModel.setArkEnabledForWallet(walletId, false)
                                }
                                if (walletId == walletState.activeWallet?.id) {
                                    if (enabled) {
                                        liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                        liquidViewModel.unloadLiquidWallet()
                                        sparkViewModel.unloadSparkWallet()
                                        arkViewModel.unloadArkWallet()
                                        lightningNodeViewModel.loadLightningWallet(walletId)
                                    } else {
                                        lightningNodeViewModel.unloadLightningWallet()
                                    }
                                }
                            },
                            onEditLiquidGapLimit = { walletId, gap ->
                                liquidViewModel.setLiquidGapLimit(walletId, gap)
                            },
                            isWalletLockAvailable = isSecurityEnabled,
                            onSetWalletLocked = { walletId, locked ->
                                if (!locked) {
                                    requestDisableWalletLock(walletId)
                                } else {
                                    enableWalletLock(walletId)
                                }
                            },
                        )
                    }
                    composable(
                        route = Screen.ImportWallet.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ImportWalletScreen(
                            onImport = { config ->
                                viewModel.importWallet(config)
                            },
                            onImportLiquidWatchOnly = { name, ctDescriptor, gapLimit ->
                                viewModel.importLiquidWatchOnlyWallet(name, ctDescriptor, gapLimit)
                            },
                            onOpenMultisigWizard = {
                                navController.navigate(Screen.MultisigImportWizard.route) {
                                    launchSingleTop = true
                                }
                            },
                            onBack = { navController.popBackStack() },
                            prefillResult = checksumHandoff,
                            onChecksumResultConsumed = {
                                checksumHandoff = null
                            },
                            existingWalletNames = existingWalletNames,
                            isLoading = uiState.isLoading,
                            error = uiState.error,
                        )
                    }
                    composable(
                        route = Screen.MultisigImportWizard.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        MultisigWizardScreen(
                            mode = MultisigWizardMode.IMPORT,
                            availableSignerWallets = multisigSignerWallets,
                            existingWalletNames = existingWalletNames,
                            isLoading = uiState.isLoading,
                            error = uiState.error,
                            onDeriveCosignerKey = { walletId, scriptType, account, customPath ->
                                (
                                    viewModel.deriveMultisigCosignerKey(walletId, scriptType, account, customPath)
                                        as? github.aeonbtc.ibiswallet.data.model.WalletResult.Success
                                )?.data
                            },
                            onCreate = { config -> viewModel.importWallet(config) },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.MultisigGenerateWizard.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        MultisigWizardScreen(
                            mode = MultisigWizardMode.GENERATE,
                            availableSignerWallets = multisigSignerWallets,
                            existingWalletNames = existingWalletNames,
                            isLoading = uiState.isLoading,
                            error = uiState.error,
                            onDeriveCosignerKey = { walletId, scriptType, account, customPath ->
                                (
                                    viewModel.deriveMultisigCosignerKey(walletId, scriptType, account, customPath)
                                        as? github.aeonbtc.ibiswallet.data.model.WalletResult.Success
                                )?.data
                            },
                            onCreate = { config -> viewModel.importWallet(config) },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.ChecksumHelper.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ChecksumHelperScreen(
                            onBack = { navController.popBackStack() },
                            onUseForImport = { phrase ->
                                checksumHandoff = phrase
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(
                        route = Screen.Tools.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ToolsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenChecksumHelper = { navController.navigate(Screen.ChecksumHelper.route) },
                            onOpenBroadcast = { navController.navigate(Screen.BroadcastTransaction.route) },
                            onOpenSignMessage = { navController.navigate(Screen.SignMessage.createRoute()) },
                            onOpenVerifyMessage = { navController.navigate(Screen.VerifyMessage.route) },
                            onOpenDecoder = { navController.navigate(Screen.Decoder.route) },
                            onOpenSweepPrivateKey = { navController.navigate(Screen.SweepPrivateKey.route) },
                        )
                    }
                    composable(
                        route = Screen.VerifyMessage.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        VerifyMessageScreen(
                            onBack = { navController.popBackStack() },
                            onVerify = { address, message, signature ->
                                viewModel.verifyMessageVariant(address, message, signature)
                            },
                        )
                    }
                    composable(
                        route = Screen.SignMessage.route,
                        arguments =
                            listOf(
                                navArgument(Screen.SignMessage.WALLET_ID_ARG) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) { entry ->
                        SignMessageScreen(
                            wallets = wallets,
                            initialWalletId = entry.arguments?.getString(Screen.SignMessage.WALLET_ID_ARG),
                            onBack = { navController.popBackStack() },
                            onSign = { walletId, address, message ->
                                viewModel.signMessage(walletId, address, message)
                            },
                        )
                    }
                    composable(
                        route = Screen.Decoder.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        DecoderScreen(
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.GenerateWallet.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        GenerateWalletScreen(
                            onGenerate = { config ->
                                viewModel.generateWallet(config)
                            },
                            onOpenMultisigWizard = {
                                navController.navigate(Screen.MultisigGenerateWizard.route) {
                                    launchSingleTop = true
                                }
                            },
                            onBack = { navController.popBackStack() },
                            existingWalletNames = existingWalletNames,
                            isLoading = uiState.isLoading,
                            error = uiState.error,
                        )
                    }
                    composable(
                        route = Screen.SweepPrivateKey.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val sweepState by viewModel.sweepState.collectAsStateWithLifecycle()
                        SweepPrivateKeyScreen(
                            sweepState = sweepState,
                            isConnected = uiState.isConnected,
                            onScanBalances = { wif, dest, rate -> viewModel.scanWifBalances(wif, dest, rate) },
                            onQuoteSweep = { wif, dest, rate -> viewModel.quoteSweepFees(wif, dest, rate) },
                            onSweep = { wif, dest, rate -> viewModel.sweepPrivateKey(wif, dest, rate) },
                            onReset = { viewModel.resetSweepState() },
                            onBack = { navController.popBackStack() },
                            isWifValid = { viewModel.isWifPrivateKey(it) },
                            isDestinationValid = { viewModel.isValidSweepDestination(it) },
                            feeEstimationState = feeEstimationState,
                            minFeeRate = minFeeRate,
                            onRefreshFees = { viewModel.fetchFeeEstimates(force = true) },
                            useSats = layer1Denomination == SecureStorage.DENOMINATION_SATS,
                            btcPrice = btcPrice,
                            fiatCurrency = priceCurrency,
                            privacyMode = privacyMode,
                            mempoolUrl = mempoolUrl,
                            mempoolServer = mempoolServer,
                        )
                    }
                    composable(
                        route = Screen.ElectrumConfig.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ServerConfigRoute(initialSection = ServerConfigSection.BITCOIN)
                    }
                    composable(
                        route = Screen.Settings.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val feeSource by viewModel.feeSourceState.collectAsStateWithLifecycle()
                        val priceSource by viewModel.priceSourceState.collectAsStateWithLifecycle()
                        val mempoolServer by viewModel.mempoolServerState.collectAsStateWithLifecycle()
                        var customMempoolUrl by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getCustomMempoolUrl())
                        }
                        var customFeeSourceUrl by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getCustomFeeSourceUrl())
                        }
                        var spendUnconfirmed by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getSpendUnconfirmed())
                        }
                        var rbfEnabled by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getRbfEnabled())
                        }
                        var requireCoinControl by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getRequireCoinControl())
                        }
                        var consolidateChange by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getConsolidateChange())
                        }
                        var dustMaxSats by remember(walletSettingsRefreshVersion) {
                            mutableLongStateOf(viewModel.getDustMaxSats())
                        }
                        var dustProtectionEnabled by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.getDustProtectionEnabled())
                        }
                        var payjoinEnabled by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.isPayjoinEnabled())
                        }
                        var nfcEnabled by remember(walletSettingsRefreshVersion) {
                            mutableStateOf(viewModel.isNfcEnabled())
                        }
                        val nfcAvailability = context.getNfcAvailability(nfcEnabled)

                        SettingsScreen(
                            currentDenomination = layer1Denomination,
                            onDenominationChange = { newDenomination ->
                                viewModel.setDenomination(newDenomination)
                            },
                            currentAppLocale = appLocale,
                            onAppLocaleChange = { locale ->
                                viewModel.setAppLocale(locale)
                            },
                            spendUnconfirmed = spendUnconfirmed,
                            onSpendUnconfirmedChange = { enabled ->
                                viewModel.setSpendUnconfirmed(enabled)
                                spendUnconfirmed = enabled
                            },
                            rbfEnabled = rbfEnabled,
                            onRbfEnabledChange = { enabled ->
                                viewModel.setRbfEnabled(enabled)
                                rbfEnabled = enabled
                            },
                            requireCoinControl = requireCoinControl,
                            onRequireCoinControlChange = { enabled ->
                                viewModel.setRequireCoinControl(enabled)
                                requireCoinControl = enabled
                            },
                            consolidateChange = consolidateChange,
                            onConsolidateChangeChange = { enabled ->
                                viewModel.setConsolidateChange(enabled)
                                consolidateChange = enabled
                            },
                            dustMaxSats = dustMaxSats,
                            onDustMaxSatsChange = { sats ->
                                viewModel.setDustMaxSats(sats)
                                dustMaxSats = sats
                            },
                            dustProtectionEnabled = dustProtectionEnabled,
                            onDustProtectionEnabledChange = { enabled ->
                                viewModel.setDustProtectionEnabled(enabled)
                                dustProtectionEnabled = enabled
                            },
                            payjoinEnabled = payjoinEnabled,
                            onPayjoinEnabledChange = { enabled ->
                                viewModel.setPayjoinEnabled(enabled)
                                payjoinEnabled = enabled
                            },
                            walletNotificationsEnabled = walletNotificationsEnabled,
                            walletNotificationDeliveryState = walletNotificationDeliveryState,
                            onWalletNotificationsEnabledChange = { enabled ->
                                if (!enabled) {
                                    updateWalletNotificationsEnabled(false)
                                } else if (!notificationPermissionGranted) {
                                    postNotificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    updateWalletNotificationsEnabled(true)
                                    if (!systemNotificationsEnabled) {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                walletNotificationsAndroidBlocked,
                                            )
                                        }
                                    }
                                }
                            },
                            foregroundConnectivityEnabled = foregroundConnectivityEnabled,
                            onForegroundConnectivityEnabledChange = { enabled ->
                                updateForegroundConnectivityEnabled(enabled)
                            },
                            nfcEnabled = nfcEnabled,
                            onNfcEnabledChange = { enabled ->
                                viewModel.setNfcEnabled(enabled)
                                nfcEnabled = enabled
                            },
                            hasNfcHardware = nfcAvailability.hasHardware,
                            isSystemNfcEnabled = nfcAvailability.isSystemEnabled,
                            supportsNfcBroadcast = nfcAvailability.supportsHce,
                            currentFeeSource = feeSource,
                            onFeeSourceChange = { newSource ->
                                val wasOnion = viewModel.isFeeSourceOnion()
                                viewModel.setFeeSource(newSource)
                                val isNowOnion = viewModel.isFeeSourceOnion()
                                if (isNowOnion && !viewModel.isTorReady()) {
                                    viewModel.startTor()
                                }
                                if (wasOnion && !isNowOnion) {
                                    viewModel.stopTor()
                                }
                            },
                            customFeeSourceUrl = customFeeSourceUrl,
                            onCustomFeeSourceUrlSave = { newUrl ->
                                val wasOnion = viewModel.isFeeSourceOnion()
                                customFeeSourceUrl = newUrl
                                viewModel.setCustomFeeSourceUrl(newUrl)
                                val isNewUrlOnion =
                                    try {
                                        java.net.URI(newUrl).host?.endsWith(".onion") == true
                                    } catch (_: Exception) {
                                        newUrl.endsWith(".onion")
                                    }
                                if (isNewUrlOnion && !viewModel.isTorReady()) {
                                    // Start Tor for .onion fee source
                                    viewModel.startTor()
                                } else if (wasOnion && !isNewUrlOnion) {
                                    // Switched from .onion to clearnet - stop Tor if nothing else needs it
                                    viewModel.stopTor()
                                }
                            },
                            currentPriceSource = priceSource,
                            onPriceSourceChange = { newSource ->
                                val wasOnion = viewModel.isPriceSourceOnion()
                                viewModel.setPriceSource(newSource)
                                val isNowOnion = viewModel.isPriceSourceOnion()
                                if (isNowOnion && !viewModel.isTorReady()) {
                                    viewModel.startTor()
                                } else if (wasOnion && !isNowOnion) {
                                    viewModel.stopTor()
                                }
                            },
                            currentPriceCurrency = priceCurrency,
                            onPriceCurrencyChange = { newCurrency ->
                                viewModel.setPriceCurrency(newCurrency)
                            },
                            historicalTxFiatEnabled = historicalTxFiatEnabled,
                            onHistoricalTxFiatEnabledChange = { enabled ->
                                viewModel.setHistoricalTxFiatEnabled(enabled)
                            },
                            currentMempoolServer = mempoolServer,
                            onMempoolServerChange = { newServer ->
                                viewModel.setMempoolServer(newServer)
                            },
                            customMempoolUrl = customMempoolUrl,
                            onCustomMempoolUrlSave = { newUrl ->
                                customMempoolUrl = newUrl
                                viewModel.setCustomMempoolUrl(newUrl)
                            },
                            currentSwipeMode = swipeMode,
                            onSwipeModeChange = { mode ->
                                viewModel.setSwipeMode(mode)
                            },
                            currentBalanceDateFormat = balanceDateFormat,
                            onBalanceDateFormatChange = { format ->
                                viewModel.setBalanceDateFormat(format)
                            },
                            currentThemeMode = themeMode,
                            onThemeModeChange = { mode ->
                                viewModel.setThemeMode(mode)
                            },
                            currentTypeface = typeface,
                            onTypefaceChange = { selectedTypeface ->
                                viewModel.setTypeface(selectedTypeface)
                            },
                            torStatus = torState.status,
                            torBootstrapProgress = torState.bootstrapProgress,
                            onOpenBitcoinElectrum = {
                                navController.navigate(Screen.ElectrumConfig.route) {
                                    launchSingleTop = true
                                }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.Layer2Options.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        var customLiquidExplorerUrl by remember(liquidSettingsRefreshVersion) {
                            mutableStateOf(liquidViewModel.getCustomLiquidExplorerUrl())
                        }
                        var customArkExplorerUrl by remember(arkExplorer) {
                            mutableStateOf(arkViewModel.getArkCustomExplorerUrl())
                        }
                        Layer2OptionsScreen(
                            liquidEnabled = isLayer2Enabled,
                            onLiquidEnabledChange = { enabled ->
                                liquidViewModel.setLayer2Enabled(enabled)
                                if (enabled && !isLayer2Enabled && !secureStorage.hasSeenLiquidEnableInfo()) {
                                    secureStorage.setHasSeenLiquidEnableInfo(true)
                                    showLiquidEnableInfoDialog = true
                                }
                            },
                            sparkEnabled = isSparkLayer2Enabled,
                            onSparkEnabledChange = { enabled ->
                                sparkViewModel.setSparkLayer2Enabled(enabled)
                                if (enabled && !isSparkLayer2Enabled && !secureStorage.hasSeenSparkEnableInfo()) {
                                    showSparkEnableInfoDialogIfNeeded()
                                }
                            },
                            arkEnabled = isArkLayer2Enabled,
                            onArkEnabledChange = { enabled ->
                                arkViewModel.setArkLayer2Enabled(enabled)
                                if (enabled && !isArkLayer2Enabled && !secureStorage.hasSeenArkEnableInfo()) {
                                    showArkEnableInfoDialogIfNeeded()
                                }
                            },
                            lightningNodeEnabled = isLightningNodeLayer2Enabled,
                            onLightningNodeEnabledChange = { enabled ->
                                lightningNodeViewModel.setLightningNodeLayer2Enabled(enabled)
                                if (enabled && !isLightningNodeLayer2Enabled) {
                                    showLightningNodeEnableInfoDialogIfNeeded()
                                }
                            },
                            onOpenLightningNodeConnection = {
                                // Layer 2 Options - add a new Lightning Node wallet
                                navController.navigate(Screen.LightningNodeConnection.createRoute())
                            },
                            currentDenomination = layer2Denomination,
                            onDenominationChange = { newDenomination ->
                                liquidViewModel.setDenomination(newDenomination)
                            },
                            currentSideSwapApiSource = sideSwapApiSource,
                            onSideSwapApiSourceChange = { newSource ->
                                liquidViewModel.setSideSwapApiSource(newSource)
                            },
                            currentLiquidExplorer = liquidExplorer,
                            onLiquidExplorerChange = { newExplorer ->
                                liquidViewModel.setLiquidExplorer(newExplorer)
                            },
                            customLiquidExplorerUrl = customLiquidExplorerUrl,
                            onCustomLiquidExplorerUrlSave = { newUrl ->
                                customLiquidExplorerUrl = newUrl
                                liquidViewModel.setCustomLiquidExplorerUrl(newUrl)
                            },
                            currentArkEsploraUrl = arkEsploraAddress,
                            onArkEsploraUrlChange = { url ->
                                val wasOnion = isOnionHostUrl(arkEsploraAddress)
                                arkViewModel.setArkEsploraAddressAndReload(url)
                                if (wasOnion && !isOnionHostUrl(url)) {
                                    viewModel.stopTor()
                                }
                            },
                            currentArkServerUrl = arkViewModel.getArkServerAddress(),
                            customArkEsploraUrl = arkViewModel.getArkCustomEsploraAddress(),
                            onCustomArkEsploraUrlSave = { url ->
                                val wasOnion = isOnionHostUrl(arkEsploraAddress)
                                arkViewModel.setArkCustomEsploraAddress(url)
                                arkViewModel.setArkEsploraAddressAndReload(url)
                                if (wasOnion && !isOnionHostUrl(url)) {
                                    viewModel.stopTor()
                                }
                            },
                            currentArkExplorer = arkExplorer,
                            onArkExplorerChange = { newExplorer ->
                                arkViewModel.setArkExplorer(newExplorer)
                            },
                            customArkExplorerUrl = customArkExplorerUrl,
                            onCustomArkExplorerUrlSave = { newUrl ->
                                customArkExplorerUrl = newUrl
                                arkViewModel.setArkCustomExplorerUrl(newUrl)
                            },
                            layer2TorStatus = arkTorState.status,
                            layer2TorBootstrapProgress = arkTorState.bootstrapProgress,
                            onOpenLiquidElectrum = {
                                navController.navigate(Screen.LiquidServerConfig.route) {
                                    launchSingleTop = true
                                }
                            },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.LightningNodeConnection.route,
                        arguments =
                            listOf(
                                navArgument(Screen.LightningNodeConnection.WALLET_ID_ARG) {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                },
                            ),
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) { entry ->
                        val editWalletId =
                            entry.arguments?.getString(Screen.LightningNodeConnection.WALLET_ID_ARG)
                        // Create mode (null walletId) - blank form for a new node wallet, reset after save.
                        // Edit mode (walletId set) - load & mutate the current node config.
                        var formKey by remember(editWalletId) { mutableIntStateOf(0) }
                        val formConfig =
                            remember(formKey, editWalletId) {
                                if (editWalletId.isNullOrBlank()) {
                                    github.aeonbtc.ibiswallet.data.model.LightningNodeConfig()
                                } else {
                                    lightningNodeViewModel.getConfig(editWalletId)
                                }
                            }
                        key(formKey, editWalletId) {
                            LightningNodeConnectionScreen(
                                walletId = editWalletId,
                                initialConfig = formConfig,
                                isTesting = isLightningTestingConnection,
                                testPhase = lightningConnectionTestPhase,
                                testResult = lightningConnectionTestResult,
                                onTest = { config -> lightningNodeViewModel.testConnection(config) },
                                onSave = { name, config ->
                                    if (!editWalletId.isNullOrBlank()) {
                                        lightningNodeViewModel.saveConfig(editWalletId, config)
                                        lightningNodeViewModel.clearConnectionTestResult()
                                        navController.popBackStack()
                                    } else {
                                        scope.launch {
                                            val result =
                                                viewModel.createLightningNodeWalletNow(
                                                    name = name,
                                                    config = config,
                                                    navigateToWallet = false,
                                                )
                                            if (result is github.aeonbtc.ibiswallet.data.model.WalletResult.Success) {
                                                // Fresh node configs are written outside saveConfig;
                                                // bump revision so Manage Wallets cards refresh.
                                                lightningNodeViewModel.notifyConfigChanged()
                                                lightningNodeViewModel.clearConnectionTestResult()
                                                formKey += 1
                                            }
                                        }
                                    }
                                },
                                onClearTest = { lightningNodeViewModel.clearConnectionTestResult() },
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                    composable(
                        route = Screen.Security.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        // Use mutableState so UI recomposes when settings change
                        var securityMethod by remember { mutableStateOf(viewModel.getSecurityMethod()) }
                        var pinCodeSet by remember { mutableStateOf(viewModel.hasPinCode()) }
                        var biometricLockEnabled by remember { mutableStateOf(viewModel.hasBiometricEnrollment()) }
                        var spendPinEnabled by remember { mutableStateOf(viewModel.isSpendPinEnabled()) }
                        var wipePinEnabled by remember { mutableStateOf(viewModel.isWipePinEnabled()) }
                        LaunchedEffect(pendingSensitiveAuth) {
                            // Sync local toggles after top-level biometric confirmations
                            // (e.g. DISABLE_PIN runs in a callback registered before entry).
                            if (pendingSensitiveAuth == null) {
                                pinCodeSet = viewModel.hasPinCode()
                                biometricLockEnabled = viewModel.hasBiometricEnrollment()
                                spendPinEnabled = viewModel.isSpendPinEnabled()
                                wipePinEnabled = viewModel.isWipePinEnabled()
                                securityMethod = viewModel.getSecurityMethod()
                            }
                        }
                        var lockTiming by remember { mutableStateOf(viewModel.getLockTiming()) }
                        var screenshotsDisabled by remember { mutableStateOf(viewModel.getDisableScreenshots()) }
                        var clearClipboardMode by remember {
                            mutableStateOf(viewModel.getClearClipboardMode())
                        }
                        var randomizePinPad by remember { mutableStateOf(viewModel.getRandomizePinPad()) }
                        var biometricSpendConfirmEnabled by remember {
                            mutableStateOf(viewModel.isBiometricSpendConfirmEnabled())
                        }
                        var duressEnabled by remember { mutableStateOf(viewModel.isDuressEnabled()) }
                        var autoWipeThreshold by remember { mutableStateOf(viewModel.getAutoWipeThreshold()) }
                        var cloakModeEnabled by remember { mutableStateOf(viewModel.isCloakModeEnabled()) }
                        var pendingBiometricEnrollment by remember { mutableStateOf(false) }
                        val isDuressMode by viewModel.isDuressMode.collectAsStateWithLifecycle()
                        // Check if device has biometric hardware
                        val biometricManager = BiometricManager.from(context)
                        val isBiometricAvailable =
                            biometricManager.canAuthenticate(
                                BiometricManager.Authenticators.BIOMETRIC_STRONG,
                            ) == BiometricManager.BIOMETRIC_SUCCESS

                        LaunchedEffect(pendingBiometricEnrollment) {
                            if (!pendingBiometricEnrollment) return@LaunchedEffect
                            val hostActivity = activity
                            if (hostActivity == null) {
                                pendingBiometricEnrollment = false
                                snackbarHostState.showSnackbar(biometricUnavailableMessage)
                                return@LaunchedEffect
                            }
                            val cryptoObject =
                                withContext(Dispatchers.Default) {
                                    runCatching {
                                        secureStorage.createSpendSecretBiometricEnrollmentCryptoObject()
                                    }.getOrNull()
                                }
                            if (cryptoObject == null) {
                                pendingBiometricEnrollment = false
                                snackbarHostState.showSnackbar(biometricUnavailableMessage)
                                return@LaunchedEffect
                            }
                            val enrollmentPrompt =
                                BiometricPrompt(
                                    hostActivity,
                                    ContextCompat.getMainExecutor(hostActivity),
                                    object : BiometricPrompt.AuthenticationCallback() {
                                        override fun onAuthenticationSucceeded(
                                            result: BiometricPrompt.AuthenticationResult,
                                        ) {
                                            super.onAuthenticationSucceeded(result)
                                            val cipher = result.cryptoObject?.cipher
                                            if (cipher == null) {
                                                pendingBiometricEnrollment = false
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(biometricUnavailableMessage)
                                                }
                                                return
                                            }
                                            runCatching {
                                                viewModel.enrollBiometricLock(cipher)
                                            }.onSuccess {
                                                viewModel.setSecurityMethod(
                                                    SecureStorage.SecurityMethod.BIOMETRIC,
                                                )
                                                securityMethod = SecureStorage.SecurityMethod.BIOMETRIC
                                                biometricLockEnabled = true
                                                isSecurityEnabled = true
                                            }.onFailure {
                                                Log.w(
                                                    "IbisWalletApp",
                                                    "Biometric enrollment failed - ${it.message}",
                                                )
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        biometricUnavailableMessage,
                                                    )
                                                }
                                            }
                                            pendingBiometricEnrollment = false
                                        }

                                        override fun onAuthenticationError(
                                            errorCode: Int,
                                            errString: CharSequence,
                                        ) {
                                            super.onAuthenticationError(errorCode, errString)
                                            pendingBiometricEnrollment = false
                                        }
                                    },
                                )
                            val promptInfo =
                                BiometricPrompt.PromptInfo.Builder()
                                    .setTitle(
                                        hostActivity.getString(R.string.biometric_prompt_unlock_ibis_wallet),
                                    )
                                    .setSubtitle(
                                        hostActivity.getString(R.string.biometric_prompt_access_wallet),
                                    )
                                    .setNegativeButtonText(hostActivity.getString(R.string.loc_51bac044))
                                    .setAllowedAuthenticators(
                                        BiometricManager.Authenticators.BIOMETRIC_STRONG,
                                    )
                                    .build()
                            enrollmentPrompt.authenticate(promptInfo, cryptoObject)
                        }

                        SecurityScreen(
                            currentSecurityMethod = securityMethod,
                            isPinCodeSet = pinCodeSet,
                            isBiometricLockEnabled = biometricLockEnabled,
                            currentLockTiming = lockTiming,
                            isBiometricAvailable = isBiometricAvailable,
                            screenshotsDisabled = screenshotsDisabled,
                            clearClipboardMode = clearClipboardMode,
                            randomizePinPad = randomizePinPad,
                            isSpendPinEnabled = spendPinEnabled,
                            isBiometricSpendConfirmEnabled = biometricSpendConfirmEnabled,
                            isDuressEnabled = duressEnabled,
                            isDuressMode = isDuressMode,
                            hasWallet = walletState.wallets.isNotEmpty(),
                            autoWipeThreshold = autoWipeThreshold,
                            isWipePinEnabled = wipePinEnabled,
                            isCloakModeEnabled = cloakModeEnabled,
                            onSetPinCode = { pin ->
                                runCatching {
                                    viewModel.savePin(pin)
                                }.onSuccess {
                                    // Biometric stays the primary method when it is
                                    // enrolled; the new PIN is an additional fallback.
                                    if (!biometricLockEnabled) {
                                        viewModel.setSecurityMethod(SecureStorage.SecurityMethod.PIN)
                                        securityMethod = SecureStorage.SecurityMethod.PIN
                                    }
                                    pinCodeSet = true
                                    isSecurityEnabled = true
                                }.onFailure {
                                    Log.w("IbisWalletApp", "Save PIN failed - ${it.message}")
                                    scope.launch {
                                        snackbarHostState.showSnackbar(walletOperationFailedMessage)
                                    }
                                }
                            },
                            onEnableBiometric = {
                                pendingBiometricEnrollment = true
                            },
                            onDisableBiometric = {
                                runCatching {
                                    viewModel.disableBiometricLock()
                                }.onSuccess {
                                    biometricLockEnabled = false
                                    biometricSpendConfirmEnabled = false
                                    securityMethod = SecureStorage.SecurityMethod.PIN
                                }.onFailure {
                                    Log.w("IbisWalletApp", "Disable biometric failed - ${it.message}")
                                    scope.launch {
                                        snackbarHostState.showSnackbar(walletOperationFailedMessage)
                                    }
                                }
                            },
                            onDisablePin = {
                                // Prove biometric unlock works BEFORE deleting the PIN: after
                                // this the biometric wrap is the only way into the wallet, so a
                                // stale/invalidated key must never be able to trigger it.
                                pendingSensitiveAuth =
                                    PendingSensitiveAuth(
                                        securityMethod = SecureStorage.SecurityMethod.BIOMETRIC,
                                        purpose = SensitiveAuthPurpose.DISABLE_PIN,
                                        action = {
                                            runCatching {
                                                viewModel.disablePinLock()
                                            }.onSuccess {
                                                pinCodeSet = false
                                                spendPinEnabled = false
                                                // The Wipe PIN is entered on the PIN pad.
                                                viewModel.clearWipePin()
                                                wipePinEnabled = false
                                                securityMethod = SecureStorage.SecurityMethod.BIOMETRIC
                                            }.onFailure {
                                                Log.w("IbisWalletApp", "Disable PIN failed - ${it.message}")
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(walletOperationFailedMessage)
                                                }
                                            }
                                        },
                                    )
                            },
                            onDisableSecurity = {
                                scope.launch {
                                    // If duress is configured (normal persona only - App Lock
                                    // is hidden in duress), remove the isolated decoy wallet
                                    // first. Otherwise setSecurityMethod(NONE) refuses to
                                    // downgrade while duress isolation is active.
                                    if (duressEnabled) {
                                        if (isDuressMode) {
                                            snackbarHostState.showSnackbar(walletOperationFailedMessage)
                                            return@launch
                                        }
                                        val cleared =
                                            viewModel.disableDuressSuspend(
                                                onDeleteL2Data = { walletId ->
                                                    liquidViewModel.deleteWalletData(walletId)
                                                    sparkViewModel.deleteWalletData(walletId)
                                                    arkViewModel.deleteWalletData(walletId)
                                                    lightningNodeViewModel.deleteWalletData(walletId)
                                                },
                                            )
                                        if (!cleared) {
                                            snackbarHostState.showSnackbar(walletOperationFailedMessage)
                                            return@launch
                                        }
                                        duressEnabled = false
                                    }
                                    // Migrate secrets first - setSecurityMethod(NONE) throws
                                    // in a duress session (decoy master cannot decrypt the
                                    // real wallet) and is transactional, so a failure
                                    // leaves PIN hash + method untouched. Only mutate
                                    // the rest after it succeeds - clearPin before a
                                    // failed migration used to brick the lock screen.
                                    runCatching {
                                        // onDisableSecurity is only reachable after the
                                        // Security screen's explicit disable confirmation,
                                        // which serves as the downgrade-risk acknowledgment.
                                        viewModel.setSecurityMethod(
                                            SecureStorage.SecurityMethod.NONE,
                                            acknowledgedDowngradeRisk = true,
                                        )
                                    }.onSuccess {
                                        // Disabling security also disables auto-wipe / wipe PIN / spend confirmation
                                        viewModel.setAutoWipeThreshold(SecureStorage.AutoWipeThreshold.DISABLED)
                                        autoWipeThreshold = SecureStorage.AutoWipeThreshold.DISABLED
                                        viewModel.clearWipePin()
                                        wipePinEnabled = false
                                        viewModel.setSpendPinEnabled(false)
                                        spendPinEnabled = false
                                        viewModel.setBiometricSpendConfirmEnabled(false)
                                        biometricSpendConfirmEnabled = false
                                        viewModel.clearPin()
                                        pinCodeSet = false
                                        biometricLockEnabled = false
                                        securityMethod = SecureStorage.SecurityMethod.NONE
                                        isSecurityEnabled = false
                                    }.onFailure {
                                        Log.w("IbisWalletApp", "Disable security failed - ${it.message}")
                                        snackbarHostState.showSnackbar(walletOperationFailedMessage)
                                    }
                                }
                            },
                            onLockTimingChange = { timing ->
                                viewModel.setLockTiming(timing)
                                lockTiming = timing
                            },
                            onScreenshotsDisabledChange = { disabled ->
                                viewModel.setDisableScreenshots(disabled)
                                screenshotsDisabled = disabled
                                val activity = context as? android.app.Activity
                                if (disabled) {
                                    activity?.window?.setFlags(
                                        android.view.WindowManager.LayoutParams.FLAG_SECURE,
                                        android.view.WindowManager.LayoutParams.FLAG_SECURE,
                                    )
                                } else {
                                    activity?.window?.clearFlags(
                                        android.view.WindowManager.LayoutParams.FLAG_SECURE,
                                    )
                                }
                            },
                            onClearClipboardModeChange = { mode ->
                                viewModel.setClearClipboardMode(mode)
                                clearClipboardMode = mode
                            },
                            onRandomizePinPadChange = { enabled ->
                                viewModel.setRandomizePinPad(enabled)
                                randomizePinPad = enabled
                            },
                            onSpendPinEnabledChange = { enabled ->
                                viewModel.setSpendPinEnabled(enabled)
                                spendPinEnabled = enabled
                                if (enabled) {
                                    // Spend confirmation is mutually exclusive.
                                    biometricSpendConfirmEnabled = false
                                }
                            },
                            onBiometricSpendConfirmChange = { enabled ->
                                viewModel.setBiometricSpendConfirmEnabled(enabled)
                                biometricSpendConfirmEnabled = enabled
                                if (enabled) {
                                    spendPinEnabled = false
                                }
                            },
                            onSetupDuress = { pin, config ->
                                viewModel.setupDuress(
                                    pin = pin,
                                    config = config,
                                    onSuccess = { duressEnabled = true },
                                    onError = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = duressSetupErrorMessage,
                                            )
                                        }
                                    },
                                )
                            },
                            onDisableDuress = {
                                viewModel.disableDuress(
                                    onComplete = { duressEnabled = false },
                                    onDeleteL2Data = { walletId ->
                                        liquidViewModel.deleteWalletData(walletId)
                                        sparkViewModel.deleteWalletData(walletId)
                                        arkViewModel.deleteWalletData(walletId)
                                        lightningNodeViewModel.deleteWalletData(walletId)
                                    },
                                )
                            },
                            onAutoWipeThresholdChange = { threshold ->
                                viewModel.setAutoWipeThreshold(threshold)
                                autoWipeThreshold = threshold
                            },
                            onSetupWipePin = { pin ->
                                viewModel.saveWipePin(pin)
                                wipePinEnabled = true
                            },
                            onDisableWipePin = {
                                viewModel.clearWipePin()
                                wipePinEnabled = false
                            },
                            onEnableCloakMode = { code ->
                                viewModel.enableCloakMode(code)
                                cloakModeEnabled = true
                            },
                            onDisableCloakMode = {
                                viewModel.disableCloakMode()
                                cloakModeEnabled = false
                            },
                            onRestartApp = {
                                viewModel.stopTor()
                                val ctx = navController.context
                                val restartIntent = Intent(
                                    ctx,
                                    github.aeonbtc.ibiswallet.MainActivity::class.java,
                                ).addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TASK,
                                )
                                ctx.startActivity(restartIntent)
                                kotlin.system.exitProcess(0)
                            },
                            onPinSetupActiveChange = { active -> isPinSetupActive = active },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.About.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        AboutScreen(
                            onDonateClick = { handleParsedSendInput(DONATE_BITCOIN_URI) },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = Screen.BackupRestore.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val backupWallets =
                            remember(isDuressMode, filteredWallets) {
                                viewModel.getBackupWalletEntries()
                            }
                        val backupLoading by viewModel.uiState.collectAsStateWithLifecycle()
                        val resultMessage by viewModel.fullBackupResultMessage.collectAsStateWithLifecycle()

                        BackupRestoreScreen(
                            wallets = backupWallets,
                            onBack = { navController.popBackStack() },
                            onExportFullBackup = { uri, walletIds, labelWalletIds, includeServers, includeAppSettings, password ->
                                requireSensitiveAuth {
                                    scope.launch {
                                        runCatching { arkViewModel.unloadArkWalletAndAwait() }
                                        val freshLockedAuth =
                                            authorizedLockedWalletId
                                                ?.takeIf { isLockedWalletAuthorized(it) }
                                                ?.let { setOf(it) }
                                                .orEmpty()
                                        viewModel.exportFullBackup(
                                            uri,
                                            walletIds,
                                            labelWalletIds,
                                            includeServers,
                                            includeAppSettings,
                                            password,
                                            authorizedLockedWalletIds = freshLockedAuth,
                                        )
                                    }
                                }
                            },
                            onParseFullBackup = { uri, password ->
                                val json = viewModel.parseFullBackup(uri, password)
                                val walletsArr = json.optJSONArray("wallets")
                                val previewWallets = List(walletsArr?.length() ?: 0) { i ->
                                    val entry = walletsArr?.optJSONObject(i)
                                    val walletObj = entry?.optJSONObject("wallet")
                                    val rawType = walletObj?.optString("addressType", "").orEmpty()
                                    val rawPolicy = walletObj?.optString("policyType", "").orEmpty()
                                    val displayType =
                                        if (rawPolicy == WalletPolicyType.MULTISIG.name) {
                                            "${walletObj?.optInt("multisigThreshold", 0)}-of-${walletObj?.optInt("multisigTotalCosigners", 0)} Multisig"
                                        } else {
                                            runCatching {
                                                github.aeonbtc.ibiswallet.data.model.AddressType.valueOf(rawType).displayName
                                            }.getOrElse {
                                                rawType.ifBlank { "Unknown" }
                                            }
                                        }

                                    BackupWalletEntry(
                                        id = i.toString(),
                                        name = walletObj?.optString("name", "Unnamed") ?: "Unnamed",
                                        type = displayType,
                                        isWatchOnly = walletObj?.optBoolean("isWatchOnly", false) == true,
                                        hasLabels = entry?.has("labels") == true,
                                    )
                                }
                                FullBackupPreview(
                                    wallets = previewWallets,
                                    hasServers = json.has("serverSettings") || json.has("electrumServers"),
                                    hasLiquidServers =
                                        json.has("liquidServers") ||
                                            json.optJSONObject("serverSettings")?.has("liquidServers") == true,
                                    hasAppSettings = json.has("appSettings"),
                                    exportedAt = json.optString("exportedAt", "Unknown"),
                                )
                            },
                            onImportFullBackup = { uri, password, walletIds, labelWalletIds, importServers, importAppSettings ->
                                scope.launch {
                                    try {
                                        val json = viewModel.parseFullBackup(uri, password)
                                        val restored =
                                            viewModel.importFullBackup(
                                                json,
                                                walletIds,
                                                labelWalletIds,
                                                importServers,
                                                importAppSettings,
                                            )
                                         if (restored && (importServers || importAppSettings)) {
                                             viewModel.reloadRestoredAppSettings()
                                             liquidViewModel.reloadRestoredSettings()
                                             sparkViewModel.reloadRestoredSettings()
                                             arkViewModel.reloadRestoredSettings()
                                             lightningNodeViewModel.reloadRestoredSettings()
                                         } else if (restored) {
                                             arkViewModel.reloadRestoredSettings()
                                         }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (_: Exception) {
                                        viewModel.setFullBackupResult("Restore failed")
                                    }
                                }
                            },
                            isLoading = backupLoading.isLoading,
                            resultMessage = resultMessage,
                            onClearResult = { viewModel.clearFullBackupResult() },
                        )
                    }
                    composable(
                        route = Screen.AllAddresses.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ObserveDerivedWalletSnapshots(viewModel, liquidViewModel)
                        val bitcoinAddressBook by viewModel.allAddresses.collectAsStateWithLifecycle()
                        val liquidAddressBook by liquidViewModel.allLiquidAddresses.collectAsStateWithLifecycle()
                        val liquidUtxosForAddresses by liquidViewModel.allLiquidUtxos.collectAsStateWithLifecycle()
                        if (isLiquidAvailable && activeLayer == WalletLayer.LAYER2) {
                            AllAddressesScreen(
                                receiveAddresses = liquidAddressBook.first,
                                changeAddresses = liquidAddressBook.second,
                                usedAddresses = liquidAddressBook.third,
                                denomination = layer2Denomination,
                                privacyMode = privacyMode,
                                accentColor = LiquidTeal,
                                labelAccentColor = LiquidTeal,
                                addressEdgeCharacters = 25,
                                addressMaxLines = 2,
                                useMultilineTruncatedAddress = false,
                                assetUtxos = liquidUtxosForAddresses,
                                onSaveLabel = { address, label ->
                                    activeWalletId?.let { walletId ->
                                        liquidViewModel.saveLiquidAddressLabel(walletId, address, label)
                                    }
                                },
                                onDeleteLabel = { address ->
                                    activeWalletId?.let { walletId ->
                                        liquidViewModel.deleteLiquidAddressLabel(walletId, address)
                                    }
                                },
                            )
                        } else if (isLightningAvailable) {
                            AllAddressesScreen(
                                receiveAddresses = lightningOnchainState.receiveAddresses,
                                changeAddresses = lightningOnchainState.changeAddresses,
                                usedAddresses = lightningOnchainState.usedAddresses,
                                denomination = layer1Denomination,
                                privacyMode = privacyMode,
                                accentColor = BitcoinOrange,
                                changeTabHelperText =
                                    stringResource(R.string.ln_node_onchain_change_unavailable),
                                emptyChangeMessage =
                                    stringResource(R.string.ln_node_onchain_change_unavailable),
                            )
                        } else {
                            AllAddressesScreen(
                                receiveAddresses = bitcoinAddressBook.first,
                                changeAddresses = bitcoinAddressBook.second,
                                usedAddresses = bitcoinAddressBook.third,
                                denomination = layer1Denomination,
                                privacyMode = privacyMode,
                                onSaveLabel = { address, label ->
                                    viewModel.saveAddressLabel(address, label)
                                },
                                onDeleteLabel = { address ->
                                    viewModel.deleteAddressLabel(address)
                                },
                            )
                        }
                    }
                    composable(
                        route = Screen.AllUtxos.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ObserveDerivedWalletSnapshots(viewModel, liquidViewModel)
                        val liquidUtxos by liquidViewModel.allLiquidUtxos.collectAsStateWithLifecycle()
                        if (isLiquidAvailable && activeLayer == WalletLayer.LAYER2) {
                            AllUtxosScreen(
                                utxos = liquidUtxos,
                                denomination = layer2Denomination,
                                btcPrice = btcPrice,
                                fiatCurrency = priceCurrency,
                                privacyMode = privacyMode,
                                spendUnconfirmed = true,
                                dateFormat = balanceDateFormat,
                                addressEdgeCharacters = 10,
                                onFreezeUtxo = { outpoint, frozen ->
                                    liquidViewModel.setLiquidUtxoFrozen(outpoint, frozen)
                                },
                                onSendFromUtxo = { utxo ->
                                    liquidViewModel.setPreSelectedLiquidUtxo(utxo)
                                    liquidViewModel.updateSendDraft(
                                        SendScreenDraft(
                                            assetId = utxo.assetId,
                                            selectedUtxoOutpoints = listOf(utxo.outpoint),
                                        ),
                                    )
                                    liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletState.activeWallet?.id)
                                    navController.navigate(Screen.Send.route)
                                },
                                onSaveLabel = { address, label ->
                                    activeWalletId?.let { walletId ->
                                        liquidViewModel.saveLiquidAddressLabel(walletId, address, label)
                                    }
                                },
                                onDeleteLabel = { address ->
                                    activeWalletId?.let { walletId ->
                                        liquidViewModel.deleteLiquidAddressLabel(walletId, address)
                                    }
                                },
                            )
                        } else if (isLightningAvailable) {
                            AllUtxosScreen(
                                utxos = lightningOnchainState.utxos,
                                denomination = layer1Denomination,
                                btcPrice = btcPrice,
                                fiatCurrency = priceCurrency,
                                privacyMode = privacyMode,
                                spendUnconfirmed = true,
                                dateFormat = balanceDateFormat,
                                onSendFromUtxo = { utxo ->
                                    lightningNodeViewModel.setPreSelectedOnchainUtxo(utxo)
                                    navController.navigate(Screen.Send.route)
                                },
                            )
                        } else {
                            val utxos by viewModel.allUtxos.collectAsStateWithLifecycle()

                            AllUtxosScreen(
                                utxos = utxos,
                                denomination = layer1Denomination,
                                btcPrice = btcPrice,
                                fiatCurrency = priceCurrency,
                                privacyMode = privacyMode,
                                spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                dateFormat = balanceDateFormat,
                                onFreezeUtxo = { outpoint, frozen ->
                                    viewModel.setUtxoFrozen(outpoint, frozen)
                                },
                                onSendFromUtxo = { utxo ->
                                    viewModel.setPreSelectedUtxo(utxo)
                                    navController.navigate(Screen.Send.route)
                                },
                                onSaveLabel = { address, label ->
                                    viewModel.saveAddressLabel(address, label)
                                },
                                onDeleteLabel = { address ->
                                    viewModel.deleteAddressLabel(address)
                                },
                            )
                        }
                    }
                    composable(
                        route = Screen.PsbtExport.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val psbtState by viewModel.psbtState.collectAsStateWithLifecycle()
                        val psbtQrDensity by viewModel.psbtQrDensityState.collectAsStateWithLifecycle()
                        val psbtQrBrightness by viewModel.psbtQrBrightnessState.collectAsStateWithLifecycle()
                        PsbtScreen(
                            psbtState = psbtState,
                            uiState = uiState,
                            privacyMode = privacyMode,
                            qrDensity = psbtQrDensity,
                            onQrDensityChange = { density ->
                                viewModel.setPsbtQrDensity(density)
                            },
                            qrBrightness = psbtQrBrightness,
                            onQrBrightnessChange = { brightness ->
                                viewModel.setPsbtQrBrightness(brightness)
                            },
                            onSignedDataReceived = { data ->
                                viewModel.setSignedTransactionData(data)
                            },
                            onConfirmBroadcast = {
                                requireSpendAuth { viewModel.confirmBroadcast() }
                            },
                            onCancelBroadcast = {
                                viewModel.cancelBroadcast()
                            },
                            onBack = {
                                viewModel.clearPsbtState()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(
                        route = Screen.LiquidPsetExport.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val liquidPsetState by liquidViewModel.psetState.collectAsStateWithLifecycle()
                        val psbtQrDensity by viewModel.psbtQrDensityState.collectAsStateWithLifecycle()
                        val psbtQrBrightness by viewModel.psbtQrBrightnessState.collectAsStateWithLifecycle()
                        LiquidPsetScreen(
                            psetState = liquidPsetState,
                            isConnected = isLiquidConnected,
                            privacyMode = privacyMode,
                            qrDensity = psbtQrDensity,
                            onQrDensityChange = { density ->
                                viewModel.setPsbtQrDensity(density)
                            },
                            qrBrightness = psbtQrBrightness,
                            onQrBrightnessChange = { brightness ->
                                viewModel.setPsbtQrBrightness(brightness)
                            },
                            onSignedDataReceived = { data ->
                                liquidViewModel.setSignedPsetData(data)
                            },
                            onConfirmBroadcast = {
                                requireSpendAuth { liquidViewModel.confirmBroadcastPset() }
                            },
                            onCancelBroadcast = {
                                liquidViewModel.cancelPsetBroadcast()
                            },
                            onBack = {
                                liquidViewModel.cancelPsetFlow()
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(
                        route = Screen.BroadcastTransaction.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val manualBroadcastState by viewModel.manualBroadcastState.collectAsStateWithLifecycle()

                        BroadcastTransactionScreen(
                            broadcastState = manualBroadcastState,
                            isConnected = uiState.isConnected,
                            privacyMode = privacyMode,
                            onPreview = { data ->
                                viewModel.previewManualBroadcast(data)
                            },
                            onBroadcast = { data ->
                                requireSpendAuth { viewModel.broadcastManualTransaction(data) }
                            },
                            onClear = {
                                viewModel.clearManualBroadcastState()
                            },
                            onBack = {
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(
                        route = Screen.SignTransaction.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        val signState by viewModel.signState.collectAsStateWithLifecycle()
                        val signQrDensity by viewModel.psbtQrDensityState.collectAsStateWithLifecycle()
                        val signQrBrightness by viewModel.psbtQrBrightnessState.collectAsStateWithLifecycle()
                        SignTransactionScreen(
                            signState = signState,
                            privacyMode = privacyMode,
                            qrDensity = signQrDensity,
                            onQrDensityChange = { density ->
                                viewModel.setPsbtQrDensity(density)
                            },
                            qrBrightness = signQrBrightness,
                            onQrBrightnessChange = { brightness ->
                                viewModel.setPsbtQrBrightness(brightness)
                            },
                            onInputReceived = { data ->
                                viewModel.setSignerInput(data)
                            },
                            onSign = {
                                requireSpendAuth { viewModel.signImportedPsbt() }
                            },
                            onClear = {
                                viewModel.clearSignState()
                            },
                            onBack = {
                                viewModel.clearSignState()
                                navController.popBackStack()
                            },
                        )
                    }

                    // ── Layer 2 routes ──
                    composable(
                        route = Screen.LiquidServerConfig.route,
                        enterTransition = { slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) },
                        exitTransition = { slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) },
                        popEnterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = tween(300),
                            )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(300),
                            )
                        },
                    ) {
                        ServerConfigRoute(initialSection = ServerConfigSection.LIQUID)
                    }

                    composable(route = Screen.Layer2Center.route) {
                        // Provider-agnostic Layer 2 center rail: the open route renders
                        // whichever provider is active, so a provider switch never
                        // navigates or resets the open screen.
                        // One shared layer-pill handler for every provider branch (F6):
                        // same tap, same landing, regardless of which center screen is open.
                        val onCenterLayerSelected: (WalletLayer) -> Unit = { layer ->
                            liquidViewModel.setActiveLayer(layer, walletState.activeWallet?.id)
                            if (!navController.popBackStack()) {
                                navController.navigate(Screen.Balance.route) {
                                    popUpTo(Screen.Layer2Center.route) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        }
                        if (!isLayer2Available) {
                            LaunchedEffect(Unit) {
                                navController.navigate(Screen.Balance.route) {
                                    popUpTo(Screen.Layer2Center.route) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                            return@composable
                        }
                        when (activeLayer2Provider) {
                            Layer2Provider.LIQUID -> {
                                ObserveDerivedWalletSnapshots(viewModel, liquidViewModel)
                                DisposableEffect(Unit) {
                                    liquidViewModel.setSwapScreenActive(true)
                                    onDispose {
                                        liquidViewModel.setSwapScreenActive(false)
                                    }
                                }
                                val liquidSwapState by liquidViewModel.swapState.collectAsStateWithLifecycle()
                                val pendingLiquidSwaps by liquidViewModel.pendingSwaps.collectAsStateWithLifecycle()
                                val liquidSwapLimits by liquidViewModel.swapLimits.collectAsStateWithLifecycle()
                                val liquidUtxos by liquidViewModel.allLiquidUtxos.collectAsStateWithLifecycle()
                                Column(modifier = Modifier.fillMaxSize()) {
                                    val bitcoinSwapUtxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                                    LayerSwitcher(
                                        activeLayer = activeLayer,
                                        onLayerSelected = onCenterLayerSelected,
                                        isSwapSelected = true,
                                        isSwapEnabled = swapEnabledForWallet,
                                        isLayer1Enabled = isLayer1EnabledForWallet,
                                        layer2Color = layer2Accent,
                                        layer2Label = layer2Label,
                                        onSwap = { },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        key(activeWalletId) {
                                        SwapScreen(
                                            swapState = liquidSwapState,
                                            pendingSwaps = pendingLiquidSwaps,
                                            swapLimitsByService = liquidSwapLimits,
                                            sideSwapEnabled = sideSwapApiSource != SecureStorage.SIDESWAP_API_DISABLED,
                                            btcBalanceSats = walletState.balanceSats.toLong(),
                                            lbtcBalanceSats = liquidState.balanceSats,
                                            btcUtxos = bitcoinSwapUtxos,
                                            liquidUtxos = liquidUtxos,
                                            spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                            btcPrice = btcPrice,
                                            fiatCurrency = priceCurrency,
                                            privacyMode = privacyMode,
                                            denomination = layer2Denomination,
                                            dateFormat = balanceDateFormat,
                                            feeEstimationState = feeEstimationState,
                                            minFeeRate = minFeeRate,
                                            onFetchLimits = { direction, service ->
                                                liquidViewModel.fetchSwapLimits(direction, service)
                                            },
                                            onRefreshBitcoinFees = { viewModel.fetchFeeEstimates(force = true) },
                                            onPrepareSwapReview = { direction, amount, service, selectedUtxos, destinationAddress, label, usesMaxAmount, fundingFeeRateOverride ->
                                                liquidViewModel.prepareSwapReview(
                                                    direction = direction,
                                                    amountSats = amount,
                                                    service = service,
                                                    selectedUtxos = selectedUtxos,
                                                    bitcoinWalletAddress = walletState.currentAddress,
                                                    destinationAddress = destinationAddress,
                                                    label = label,
                                                    usesMaxAmount = usesMaxAmount,
                                                    fundingFeeRateOverride = fundingFeeRateOverride,
                                                    resolveBitcoinMaxSend = { address, feeRate, selectedFundingUtxos ->
                                                        viewModel.getMaxBitcoinSpendableForSwap(
                                                            recipientAddress = address,
                                                            feeRate = feeRate,
                                                            selectedUtxos = selectedFundingUtxos,
                                                        )
                                                    },
                                                    previewBitcoinFunding = { address, amountSats, feeRate, selectedFundingUtxos, isMaxSend ->
                                                        viewModel.previewBitcoinFundingForSwap(
                                                            recipientAddress = address,
                                                            amountSats = amountSats,
                                                            feeRate = feeRate,
                                                            selectedUtxos = selectedFundingUtxos,
                                                            isMaxSend = isMaxSend,
                                                        )
                                                    },
                                                )
                                            },
                                            onExecuteSwap = { pendingSwap, selectedUtxos ->
                                                requireSpendAuth {
                                                    liquidViewModel.executeSwap(pendingSwap, selectedUtxos) { address, amountSats, feeRate, fundingUtxos, isMaxSend ->
                                                        viewModel.sendBitcoinForSwap(
                                                            recipientAddress = address,
                                                            amountSats = amountSats,
                                                            feeRate = feeRate,
                                                            selectedUtxos = fundingUtxos,
                                                            isMaxSend = isMaxSend,
                                                        )
                                                    }
                                                }
                                            },
                                            onCancelPreparedReview = {
                                                liquidViewModel.discardPreparedSwapReview()
                                            },
                                            onResetSwap = { liquidViewModel.resetSwapState() },
                                            onDismissFailedSwap = { liquidViewModel.dismissFailedSwap() },
                                            onToggleDenomination = toggleLayer2Denomination,
                                            onOpenLayer2Options = {
                                                navController.navigate(Screen.Layer2Options.route) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            isLiquidConnected = isLiquidConnected,
                                            isLiquidConnecting = showLiquidConnecting,
                                            liquidBannerDismissed = liquidBannerDismissed,
                                            hasLiquidServerConfigured =
                                                liquidServersState.hasUserSelectedServer &&
                                                    liquidServersState.activeServerId != null,
                                            onConnectLiquidServer = {
                                                liquidServersState.activeServerId?.let(liquidViewModel::connectToLiquidServer)
                                            },
                                            onOpenLiquidServerSettings = {
                                                navController.navigate(Screen.LiquidServerConfig.route) {
                                                    launchSingleTop = true
                                                }
                                            },
                                            onDismissLiquidBanner = {
                                                liquidViewModel.dismissLiquidConnectionBanner()
                                            },
                                        )
                                        }
                                    }
                                }
                            }
                            Layer2Provider.LIGHTNING -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    LayerSwitcher(
                                        activeLayer = activeLayer,
                                        onLayerSelected = onCenterLayerSelected,
                                        isSwapSelected = true,
                                        isSwapEnabled = swapEnabledForWallet,
                                        isLayer1Enabled = isLayer1EnabledForWallet,
                                        layer2Color = layer2Accent,
                                        layer2Label = layer2Label,
                                        centerMode = LayerSwitcherCenterMode.CHANNELS,
                                        onSwap = { },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        val lightningPeers by lightningNodeViewModel.peers.collectAsStateWithLifecycle()
                                        val lightningPeersLoading by lightningNodeViewModel.peersLoading.collectAsStateWithLifecycle()
                                        val lightningChannelOp by lightningNodeViewModel.channelOpState.collectAsStateWithLifecycle()
                                        key(activeWalletId) {
                                        LightningNodeChannelsScreen(
                                            channels = lightningChannels,
                                            isLoading = lightningChannelsLoading,
                                            error = lightningChannelsError,
                                            isConnected = visibleLightningConnected,
                                            isConnecting = visibleLightningConnecting,
                                            connectionType = visibleLightningState.connectionType,
                                            denomination = layer2Denomination,
                                            privacyMode = privacyMode,
                                            onRefresh = { lightningNodeViewModel.refreshChannels() },
                                            peers = lightningPeers,
                                            peersLoading = lightningPeersLoading,
                                            channelOpState = lightningChannelOp,
                                            onRefreshPeers = { lightningNodeViewModel.refreshPeers() },
                                            onConnectPeer = { pubkey, host ->
                                                lightningNodeViewModel.connectPeer(pubkey, host)
                                            },
                                            onDisconnectPeer = { pubkey, force ->
                                                lightningNodeViewModel.disconnectPeer(pubkey, force)
                                            },
                                            onOpenChannel = { pubkey, amount, fee, isPrivate, push, closeAddr, peerHost ->
                                                requireSpendAuth {
                                                    lightningNodeViewModel.openChannel(
                                                        pubkey,
                                                        amount,
                                                        fee,
                                                        isPrivate,
                                                        push,
                                                        closeAddr,
                                                        peerHost,
                                                    )
                                                }
                                            },
                                            onCloseChannel = { channel, force, fee, addr ->
                                                requireSpendAuth {
                                                    lightningNodeViewModel.closeChannel(channel, force, fee, addr)
                                                }
                                            },
                                            onUpdateFeePolicy = { channel, baseMsat, ppm, cltv ->
                                                lightningNodeViewModel.updateChannelFeePolicy(channel, baseMsat, ppm, cltv)
                                            },
                                            onResetChannelOp = { lightningNodeViewModel.resetChannelOpState() },
                                        )
                                        }
                                    }
                                }
                            }
                            Layer2Provider.SPARK -> {
                                ObserveDerivedWalletSnapshots(viewModel)
                                Column(modifier = Modifier.fillMaxSize()) {
                                    LayerSwitcher(
                                        activeLayer = activeLayer,
                                        onLayerSelected = onCenterLayerSelected,
                                        isSwapSelected = true,
                                        isSwapEnabled = swapEnabledForWallet,
                                        layer2Color = layer2Accent,
                                        layer2Label = layer2Label,
                                        onSwap = { },
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        val sparkFundingUtxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                                        key(activeWalletId) {
                                        SparkTransferScreen(
                                            sparkState = visibleSparkState,
                                            receiveState = sparkReceiveState,
                                            layer1Address = walletState.currentAddress,
                                            denomination = layer2Denomination,
                                            btcPrice = btcPrice,
                                            fiatCurrency = priceCurrency,
                                            privacyMode = privacyMode,
                                            layer1BalanceSats = walletState.balanceSats.toLong(),
                                            layer1Utxos = sparkFundingUtxos,
                                            spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                            requireCoinControl = viewModel.getRequireCoinControl(),
                                            feeEstimationState = feeEstimationState,
                                            minFeeRate = minFeeRate,
                                            onRefreshBitcoinFees = { viewModel.fetchFeeEstimates(force = true) },
                                            onLoadSparkRecommendedFeeEstimates = {
                                                sparkViewModel.getRecommendedFeeEstimates()
                                            },
                                            onGenerateSparkDeposit = {
                                                sparkViewModel.receive(SparkReceiveKind.BITCOIN_ADDRESS)
                                            },
                                            onGenerateLayer1Address = { viewModel.getNewAddress() },
                                            onPreviewLayer1ToSpark = { address, amount, feeRate, isMaxSend, selectedUtxos ->
                                                viewModel.previewBitcoinFundingForSwap(
                                                    recipientAddress = address,
                                                    amountSats = amount,
                                                    feeRate = feeRate,
                                                    selectedUtxos = selectedUtxos,
                                                    isMaxSend = isMaxSend,
                                                )
                                            },
                                            onExecuteLayer1ToSpark = { address, amount, feeRate, isMaxSend, selectedUtxos, precomputedFeeSats, label ->
                                                requireSpendAuth {
                                                    scope.launch {
                                                        val (txid, depositedAmountSats) = viewModel.sendBitcoinForSwap(
                                                            recipientAddress = address,
                                                            amountSats = amount,
                                                            feeRate = feeRate,
                                                            selectedUtxos = selectedUtxos,
                                                            isMaxSend = isMaxSend,
                                                            precomputedFeeSats = precomputedFeeSats,
                                                            label = label,
                                                        )
                                                        sparkViewModel.addLocalPendingDeposit(
                                                            txid,
                                                            depositedAmountSats,
                                                            address,
                                                        )
                                                    }
                                                }
                                            },
                                            onPreviewSparkToLayer1 = { address, amount, feeSpeed, isMaxSend ->
                                                sparkViewModel.prepareSendPreview(
                                                    paymentRequest = address,
                                                    amountSats = amount,
                                                    onchainFeeSpeed = feeSpeed,
                                                    useAllFunds = isMaxSend,
                                                )
                                            },
                                            onLoadSparkWithdrawalFeeQuotes = { address, amount, isMaxSend ->
                                                sparkViewModel.getOnchainFeeQuotes(address, amount, isMaxSend)
                                            },
                                            onExecuteSparkToLayer1 = { address, amount, feeSpeed, isMaxSend, label ->
                                                requireSpendAuth {
                                                    scope.launch {
                                                        try {
                                                            val paymentId =
                                                                sparkViewModel.sendSparkWithdrawal(
                                                                    destinationAddress = address,
                                                                    amountSats = amount,
                                                                    onchainFeeSpeed = feeSpeed,
                                                                    useAllFunds = isMaxSend,
                                                                    label = label,
                                                                )
                                                            if (paymentId == null) {
                                                                val detail =
                                                                    (sparkViewModel.sendState.value as? SparkSendState.Error)
                                                                        ?.message?.takeIf { it.isNotBlank() }
                                                                snackbarHostState.showSnackbar(
                                                                    detail ?: sparkWithdrawalFailedMessage,
                                                                )
                                                            }
                                                            sparkViewModel.resetSendState()
                                                        } catch (e: CancellationException) {
                                                            throw e
                                                        } catch (e: Exception) {
                                                            snackbarHostState.showSnackbar(
                                                                e.message?.takeIf { it.isNotBlank() }
                                                                    ?: sparkWithdrawalFailedMessage,
                                                            )
                                                            sparkViewModel.resetSendState()
                                                        }
                                                    }
                                                }
                                            },
                                            onResetSparkSend = {
                                                sparkViewModel.resetSendState()
                                            },
                                            onToggleDenomination = toggleLayer2Denomination,
                                            isElectrumConnected = uiState.isConnected,
                                            isElectrumConnecting = uiState.isConnecting,
                                            electrumBannerDismissed = uiState.electrumBannerDismissed,
                                            hasElectrumServerConfigured =
                                                serversState.hasUserSelectedServer &&
                                                    serversState.activeServerId != null,
                                            onConnectElectrumServer = {
                                                serversState.activeServerId?.let(viewModel::connectToServer)
                                            },
                                            onOpenElectrumServerSettings = {
                                                navController.navigate(Screen.ElectrumConfig.route) {
                                                    launchSingleTop = true
                                                }
                                            },
                                             onDismissElectrumBanner = {
                                                 viewModel.dismissElectrumConnectionBanner()
                                             },
                                         )
                                        }
                                     }
                                 }
                            }
                            Layer2Provider.ARK -> {
                                  ObserveDerivedWalletSnapshots(viewModel)
                                  Column(modifier = Modifier.fillMaxSize()) {
                                      LayerSwitcher(
                                          activeLayer = activeLayer,
                                          onLayerSelected = onCenterLayerSelected,
                                          isSwapSelected = true,
                                          isSwapEnabled = swapEnabledForWallet,
                                          isLayer1Enabled = isLayer1EnabledForWallet,
                                          layer2Color = layer2Accent,
                                          layer2Label = layer2Label,
                                          onSwap = { },
                                          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                      )
                                      Box(modifier = Modifier.weight(1f)) {
                                          val arkFundingUtxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                                          key(activeWalletId) { ArkTransferScreen(
                                              arkState = visibleArkState,
                                              transferState = arkTransferState,
                                              layer1Address = walletState.currentAddress,
                                              layer1BalanceSats = walletState.balanceSats.toLong(),
                                              layer1Utxos = arkFundingUtxos,
                                              spendUnconfirmed = viewModel.getSpendUnconfirmed(),
                                              requireCoinControl = viewModel.getRequireCoinControl(),
                                              denomination = layer2Denomination,
                                              btcPrice = btcPrice,
                                              fiatCurrency = priceCurrency,
                                              privacyMode = privacyMode,
                                              isElectrumConnected = uiState.isConnected,
                                              isElectrumConnecting = uiState.isConnecting,
                                              electrumBannerDismissed = uiState.electrumBannerDismissed,
                                              hasElectrumServerConfigured = serversState.servers.isNotEmpty(),
                                              onConnectElectrumServer = {
                                                  serversState.activeServerId?.let(viewModel::connectToServer)
                                              },
                                              onOpenElectrumServerSettings = {
                                                  navController.navigate(Screen.ElectrumConfig.route) {
                                                      launchSingleTop = true
                                                  }
                                              },
                                              onDismissElectrumBanner = {
                                                  viewModel.dismissElectrumConnectionBanner()
                                              },
                                              feeEstimationState = feeEstimationState,
                                              minFeeRate = minFeeRate,
                                              onRefreshBitcoinFees = { viewModel.fetchFeeEstimates(force = true) },
                                              arkOnchainBoardingAvailable =
                                                  !arkViewModel.hasBip39Passphrase(
                                                      walletState.activeWallet?.id,
                                                  ) && visibleArkState.onchainWalletOpen,
                                              // Single-tx self-board funds from L1 (passphrase-capable), so it
                                              // only needs the Bark wallet loaded - not the on-chain wallet.
                                              arkSingleTxBoardingAvailable = visibleArkState.isConnected,
                                              onPrepareBoard = { amount, boardAll ->
                                                  arkViewModel.prepareBoard(amount, boardAll)
                                              },
                                              onPreviewLayer1Funding = { address, amount, feeRate, isMaxSend, selectedUtxos ->
                                                  viewModel.previewBitcoinFundingForSwap(
                                                      recipientAddress = address,
                                                      amountSats = amount,
                                                      feeRate = feeRate,
                                                      selectedUtxos = selectedUtxos,
                                                      isMaxSend = isMaxSend,
                                                  )
                                              },
                                               onExecuteBoard = { address, amount, feeRate, isMaxSend, selectedUtxos, precomputedFeeSats, label ->
                                                   val reviewedWalletId = activeWalletId
                                                   val reviewedPreview = arkTransferState as? ArkTransferState.BoardPreview
                                                  // Single-tx self-board (default) - build + sign the funding tx in L1,
                                                  // register it with Bark via boardPsbt, then broadcast. Falls back to
                                                  // the legacy 2-tx fund-then-board path when Bark rejects the PSBT.
                                                  requireSpendAuth {
                                                      scope.launch {
                                                           try {
                                                               require(reviewedWalletId == viewModel.walletState.value.activeWallet?.id &&
                                                                   reviewedPreview?.walletId == reviewedWalletId &&
                                                                   reviewedPreview?.bitcoinDepositAddress == address) {
                                                                   arkBoardBroadcastMismatchMessage
                                                               }
                                                              // Capture the reviewed preview BEFORE marking in-progress:
                                                              // markBoardFundingInProgress flips transferState, so any
                                                              // later read would miss the BoardPreview.
                                                               val preview = reviewedPreview
                                                              val funding =
                                                                  preview.boardFunding?.takeIf { it.address == address }
                                                              arkViewModel.markBoardFundingInProgress()
                                                              // Phase 1+2 (safe to fall back) - build+sign, then register
                                                              // with Bark. Nothing is registered until boardPsbt succeeds.
                                                               val outcome =
                                                                   planSingleTxBoard(
                                                                       funding = funding,
                                                                       build = {
                                                                           viewModel.buildBoardFundingTx(
                                                                               recipientAddress = address,
                                                                               amountSats = amount,
                                                                               feeRate = feeRate,
                                                                               selectedUtxos = selectedUtxos,
                                                                               isMaxSend = isMaxSend,
                                                                               precomputedFeeSats = precomputedFeeSats,
                                                                           )
                                                                       },
                                                                       register = { psbt, boardFunding ->
                                                                           arkViewModel.boardSingleTxFunding(psbt, boardFunding)
                                                                       },
                                                                   )
                                                               // Bark registered a board for a txid we did not sign:
                                                               // a second funding tx would be unregistered, so stop.
                                                               if (outcome is SingleTxBoardOutcome.TxidMismatch) {
                                                                   throw IllegalStateException(arkBoardBroadcastMismatchMessage)
                                                               }
                                                               if (outcome !is SingleTxBoardOutcome.Registered) {
                                                                  // Single-tx unavailable (legacy preview, build/sign
                                                                  // failed, or boardPsbt rejected) - L1 → Bark DEPOSIT
                                                                  // address only (Spark-style). Board later via
                                                                  // maintenance. The fallback must target the deposit
                                                                  // address - never the funding address - a different
                                                                  // tx to the funding address would have no board
                                                                  // registered for its txid. Always resolve the deposit
                                                                  // address rather than reusing `address` - under a stale
                                                                  // dialog it may hold a funding address, which Bark's
                                                                  // on-chain wallet does not watch.
                                                                  val fallbackAddress =
                                                                      arkViewModel.legacyDepositAddressForFallback()
                                                                          ?: address.takeIf { funding == null }
                                                                   if (fallbackAddress.isNullOrBlank()) {
                                                                       // Surface the real build/register error when there
                                                                       // is no legacy path (e.g. passphrase wallets).
                                                                       throw IllegalStateException(
                                                                           (outcome as? SingleTxBoardOutcome.Fallback)
                                                                               ?.cause?.message?.takeIf { it.isNotBlank() }
                                                                               ?: arkBoardNoFallbackMessage,
                                                                       )
                                                                   }
                                                                  val (txid, _) =
                                                                      viewModel.sendBitcoinForSwap(
                                                                          recipientAddress = fallbackAddress,
                                                                          amountSats = amount,
                                                                          feeRate = feeRate,
                                                                          selectedUtxos = selectedUtxos,
                                                                          isMaxSend = isMaxSend,
                                                                          precomputedFeeSats = precomputedFeeSats,
                                                                          label = label,
                                                                      )
                                                                  arkViewModel.completeLayer1Funding(txid)
                                                                  return@launch
                                                              }
                                                               val signed = outcome.signed
                                                               // Phase 3 (no fallback past this point) - the board is
                                                               // registered for signed.txid - broadcast exactly that tx.
                                                              // A broadcast failure is verified against the network
                                                              // first (Bark may have broadcast it via Esplora); only a
                                                              // genuinely missing tx surfaces as an error for retry.
                                                              // Retrying via prepare mints a fresh funding address and
                                                              // the unbroadcast board fails once its inputs are spent.
                                                              val broadcastTxid =
                                                                  viewModel.broadcastBoardFundingTx(
                                                                      signed.signedPsbtBase64,
                                                                  )
                                                              require(
                                                                  broadcastTxid.equals(
                                                                      signed.txid,
                                                                      ignoreCase = true,
                                                                  ),
                                                              ) {
                                                                  arkBoardBroadcastMismatchMessage
                                                              }
                                                              arkViewModel.completeSingleTxBoard(
                                                                  broadcastTxid,
                                                              )
                                                              if (!label.isNullOrBlank()) {
                                                                  viewModel.saveTransactionLabel(
                                                                      broadcastTxid,
                                                                      label,
                                                                  )
                                                              }
                                                          } catch (e: CancellationException) {
                                                              throw e
                                                          } catch (e: Exception) {
                                                              arkViewModel.markBoardFundingFailed(
                                                                    e.message ?: arkBoardFailedGenericMessage,
                                                               )
                                                          }
                                                      }
                                                  }
                                              },
                                              onPrepareOffboard = { dest, amount, offboardAll ->
                                                  arkViewModel.prepareOffboard(dest, amount, offboardAll)
                                              },
                                              onExecuteOffboard = { label ->
                                                  requireSpendAuth { arkViewModel.executeOffboard(label) }
                                              },
                                              onReset = { arkViewModel.resetTransferState() },
                                              onGenerateLayer1Address = { viewModel.getNewAddress() },
                                               onToggleDenomination = toggleLayer2Denomination,
                                           ) }
                                     }
                                 }
                            }
                            Layer2Provider.NONE -> Unit
                        }
                    }

                    // Legacy per-provider center routes stay registered so a restored
                    // back stack still resolves; they forward to the center destination.
                    val legacyCenterRoutes = listOf(
                        Screen.Swap.route,
                        Screen.SparkTransfer.route,
                        Screen.ArkTransfer.route,
                        Screen.LightningNodeChannels.route,
                    )
                    legacyCenterRoutes.forEach { legacyCenterRoute ->
                        composable(legacyCenterRoute) {
                            LaunchedEffect(Unit) {
                                val previousRoute =
                                    navController.previousBackStackEntry?.destination?.route
                                if (previousRoute in legacyCenterRoutes) {
                                    // Stacked legacy entries (restored multi-entry stack):
                                    // pop this entry so the legacy entry below becomes the
                                    // top and forwards itself - one collapse pass instead of
                                    // trapping an extra back-press per stacked entry (F5).
                                    navController.popBackStack()
                                } else {
                                    navController.navigate(Screen.Layer2Center.route) {
                                        popUpTo(legacyCenterRoute) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                    }

                    composable(
                        route = Screen.SparkExit.route,
                    ) {
                        ObserveDerivedWalletSnapshots(viewModel)
                        if (!isLayer2Available || !isSparkAvailable) {
                            LaunchedEffect(Unit) {
                                navController.navigate(Screen.Balance.route) {
                                    popUpTo(Screen.SparkExit.route) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                            return@composable
                        }
                        val sparkExitFlow by sparkViewModel.exitFlow.collectAsStateWithLifecycle()
                        val sparkExitUtxos by viewModel.allUtxos.collectAsStateWithLifecycle()
                        val sparkExitBackupStale by sparkViewModel.isExitBackupStale.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) {
                            // Refresh the L1 UTXO snapshot first - funding
                            // re-validation and signer binding both read it,
                            // and a stale cache could green-light spent input.
                            viewModel.refreshUtxos()
                            sparkViewModel.restoreSparkExit()
                            if (sparkViewModel.exitFlow.value is SparkExitFlowState.InProgress) {
                                runCatching { sparkViewModel.checkSparkExit() }
                            }
                        }
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f)) {
                                SparkExitScreen(
                                    exitFlow = sparkExitFlow,
                                    layer1Utxos = sparkExitUtxos,
                                    layer1Address = walletState.currentAddress,
                                    useSats = layer2Denomination == SecureStorage.DENOMINATION_SATS,
                                    privacyMode = privacyMode,
                                    feeEstimationState = feeEstimationState,
                                    sparkBalanceSats = visibleSparkState.balanceSats,
                                    unclaimedDepositSats = visibleSparkState.unclaimedDeposits.sumOf { it.amountSats },
                                    onRefreshBitcoinFees = { viewModel.fetchFeeEstimates(force = true) },
                                    onQuote = { feeRate, destination ->
                                        scope.launch {
                                            try {
                                                // Network-exact destination gate - the
                                                // sweep must parse for the loaded L1
                                                // wallet's network. The repository
                                                // additionally checksum-guards the
                                                // format, so a bypass still fails.
                                                if (!viewModel.isValidAddressForWallet(destination)) {
                                                    snackbarHostState.showSnackbar(
                                                        sparkExitInvalidDestinationMessage,
                                                    )
                                                    return@launch
                                                }
                                                sparkViewModel.quoteSparkExit(
                                                    feeRateSatPerVb = feeRate,
                                                    destination = destination,
                                                    leafScope = sparkViewModel.exitLeafScope.value,
                                                )
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    sparkErrorMessage(e),
                                                )
                                            }
                                        }
                                    },
                                    onBuild = { funding ->
                                        requireSpendAuth {
                                            scope.launch {
                                                try {
                                                    val reviewed =
                                                        sparkExitFlow as? SparkExitFlowState.QuoteReady
                                                            ?: throw IllegalStateException(
                                                                "Exit quote expired - re-quote before building",
                                                            )
                                                    sparkViewModel.buildSparkExit(
                                                        funding,
                                                        reviewed.quote,
                                                        sparkExitUtxos.toSparkExitLiveView(),
                                                        exitCpfpSigner(
                                                            viewModel,
                                                            sparkViewModel,
                                                            funding,
                                                        ),
                                                    )
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Exception) {
                                                    snackbarHostState.showSnackbar(
                                                        sparkErrorMessage(e),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onRebuild = { feeRate, funding ->
                                        requireSpendAuth {
                                            scope.launch {
                                                try {
                                                    // Both the fee-bump path (InProgress) and the
                                                    // redo path (RedoRequired) rebuild the same
                                                    // leaves; the 0.25 planner resumes from chain
                                                    // state either way.
                                                    val redo = sparkExitFlow as? SparkExitFlowState.RedoRequired
                                                    val progress =
                                                        sparkExitFlow as? SparkExitFlowState.InProgress
                                                    val destination =
                                                        redo?.quote?.destination ?: progress?.destination
                                                    val leafIds = redo?.quote?.leafIds ?: progress?.leafIds
                                                    if (destination != null && leafIds != null) {
                                                        sparkViewModel.rebuildSparkExit(
                                                            feeRate,
                                                            destination,
                                                            leafIds,
                                                            funding,
                                                            sparkExitUtxos.toSparkExitLiveView(),
                                                            exitCpfpSigner(
                                                                viewModel,
                                                                sparkViewModel,
                                                                funding,
                                                            ),
                                                        )
                                                    }
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: SparkExitAlreadyCompleteException) {
                                                    // Re-quote after a finished exit - the
                                                    // repository already painted Completed.
                                                    snackbarHostState.showSnackbar(
                                                        sparkExitDoneMessage,
                                                    )
                                                } catch (e: Exception) {
                                                    snackbarHostState.showSnackbar(
                                                        sparkErrorMessage(e),
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onCheckStatus = {
                                        scope.launch {
                                            try {
                                                sparkViewModel.checkSparkExit()
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    sparkErrorMessage(e),
                                                )
                                            }
                                        }
                                    },
                                    onDiscard = { sparkViewModel.clearSparkExit() },
                                    onExportBackup = {
                                        scope.launch {
                                            try {
                                                sparkViewModel.exportSparkExitBackup()
                                                snackbarHostState.showSnackbar(
                                                    sparkExitBackupSavedMessage,
                                                )
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    sparkErrorMessage(e),
                                                )
                                            }
                                        }
                                    },
                                    onExportExitCopy = { uri ->
                                        scope.launch {
                                            try {
                                                sparkViewModel.exportExitCopyToUri(uri)
                                                snackbarHostState.showSnackbar(
                                                    sparkExitBackupSavedMessage,
                                                )
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    sparkErrorMessage(e),
                                                )
                                            }
                                        }
                                    },
                                    onImportExitBackup = { uri ->
                                        scope.launch {
                                            try {
                                                val result =
                                                    sparkViewModel.importExitBackupFromUri(uri)
                                                snackbarHostState.showSnackbar(
                                                    resources.getQuantityString(
                                                        R.plurals.spark_exit_import_ok_format,
                                                        result.importedLeaves,
                                                        result.importedLeaves,
                                                        result.skippedForeignLeaves,
                                                        result.skippedChains,
                                                        result.skippedConflictingLeaves,
                                                    ),
                                                )
                                                sparkViewModel.refresh()
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    sparkErrorMessage(e),
                                                )
                                            }
                                        }
                                    },
                                    onBack = { navController.popBackStack() },
                                    utxoScriptHex = viewModel::fundingScriptHexForAddress,
                                    isExitBackupStale = sparkExitBackupStale,
                                    // L1 wallet tip for timelock countdowns;
                                    // null falls back to height-free text.
                                    chainTipHeight = walletState.blockHeight?.toLong(),
                                )
                            }
                        }
                    }
                     composable(
                         route = Screen.ArkLifecycle.route,
                         arguments =
                             listOf(
                                 navArgument(Screen.ArkLifecycle.TAB_ARG) {
                                     type = NavType.StringType
                                     nullable = true
                                     defaultValue = null
                                 },
                             ),
                     ) { entry ->
                            val lifecycleTab = entry.arguments?.getString(Screen.ArkLifecycle.TAB_ARG)
                             ArkLifecycleScreen(
                                 arkState = visibleArkState,
                                lifecycleState = arkLifecycleState,
                                denomination = layer2Denomination,
                                privacyMode = privacyMode,
                                dateFormat = balanceDateFormat,
                                 autoDelegatedRefreshEnabled = arkAutoDelegatedRefreshEnabled,
                                 onAutoDelegatedRefreshEnabledChange = { enabled ->
                                     arkViewModel.setArkAutoDelegatedRefreshEnabled(enabled)
                                 },
                                 autoBoardEnabled = arkAutoBoardEnabled,
                                 onAutoBoardEnabledChange = { enabled ->
                                     arkViewModel.setArkAutoBoardEnabled(enabled)
                                 },
                                 autoDbBackupEnabled = arkAutoDbBackupEnabled,
                                onAutoDbBackupEnabledChange = { enabled ->
                                    arkViewModel.setArkAutoDbBackupEnabled(enabled)
                                },
                                 autoDbBackupFolderUri = arkAutoDbBackupFolderUri,
                                 autoDbBackupLastMs = arkAutoDbBackupLastMs,
                                 latestAutoDbBackup = arkLatestAutoDbBackup,
                                 autoDbBackupLoading = arkAutoDbBackupLoading,
                                 onPickAutoDbBackupFolder = {
                                     (context as? github.aeonbtc.ibiswallet.MainActivity)
                                         ?.skipNextBackgroundLockForActivityResult()
                                     arkAutoDbBackupFolderLauncher.launch(null)
                                 },
                                 onRescanMailbox = {
                                     (visibleArkState.walletId ?: activeWalletId)?.let { id ->
                                         arkViewModel.rescanMailbox(id)
                                     }
                                 },
                                 onRebuildSession = {
                                     (visibleArkState.walletId ?: activeWalletId)?.let { id ->
                                         arkViewModel.rebuildOffChainSession(id)
                                     }
                                 },
                                 rescanBlocked = arkMailboxRescanBlocked,
                                 lastMailboxRescan = arkLastMailboxRescan,
                                 onPrepareRefresh = { ids -> arkViewModel.prepareRefresh(ids) },
                                 onExecuteRefresh = { useScheduled ->
                                     // Always delegated-first (ties to Settings → Auto delegated refresh policy).
                                     requireSpendAuth {
                                         arkViewModel.executeRefresh(
                                             delegated = true,
                                             useScheduled = useScheduled,
                                         )
                                     }
                                 },
                                 onClearStaleRefresh = {
                                     arkViewModel.clearStaleRefreshParticipations()
                                 },
                                 onDiscardPendingClaim = {
                                     arkViewModel.discardPendingClaimIfSafe()
                                 },
                                 onExportArkDb = { uri -> arkViewModel.exportArkDbToUri(uri) },
                                 onImportArkDb = { uri -> arkViewModel.importArkDbFromUri(uri) },
                                 dbTransferInProgress = arkDbTransferInProgress,
                                 onStartExit = { ids, entire ->
                                     requireSpendAuth {
                                         arkViewModel.startUnilateralExit(vtxoIds = ids, entireWallet = entire)
                                     }
                                 },
                                 onProgressExits = {
                                     requireSpendAuth { arkViewModel.progressUnilateralExits() }
                                 },
                                 onRefreshExitFeeRate = { arkViewModel.refreshExitFeeRate() },
                                 emergencyExitFeeQuote = arkEmergencyExitFeeQuote,
                                 onRefreshEmergencyExitFeeQuote = { ids ->
                                     arkViewModel.refreshEmergencyExitFeeQuote(ids)
                                 },
                                 remainingExitTransactions = arkRemainingExitTransactions,
                                 onLoadRemainingExitTransactions = { ids ->
                                     arkViewModel.loadRemainingExitTransactions(ids)
                                 },
                                 onClearRemainingExitTransactions = {
                                     arkViewModel.clearRemainingExitTransactions()
                                 },
                                 presignedExitPlan = arkPresignedExitPlan,
                                 onPresignExitPlan = { ids ->
                                     requireSpendAuth { arkViewModel.presignUnilateralExit(ids) }
                                 },
                                 onClearPresignedExitPlan = {
                                     arkViewModel.clearPresignedExitPlan()
                                 },
                                 onCopyPresignedExitPlan = {
                                     arkViewModel.presignedExitPlanJson()
                                 },
                                 onExportPresignedExitPlan = { uri ->
                                     scope.launch {
                                         runCatching {
                                             arkViewModel.exportPresignedExitPlanToUri(uri)
                                         }.onSuccess {
                                             Toast.makeText(
                                                 context,
                                                 arkExitPlanSavedMessage,
                                                 Toast.LENGTH_SHORT,
                                             ).show()
                                         }.onFailure { _ ->
                                             Toast.makeText(
                                                 context,
                                                 arkExitPlanSaveFailedMessage,
                                                 Toast.LENGTH_LONG,
                                             ).show()
                                         }
                                     }
                                 },
                                 requireExitBackupAck =
                                     remember(
                                         visibleArkState.walletId,
                                         activeWalletId,
                                         arkDbBackupProtectionRevision,
                                         arkAutoDbBackupEnabled,
                                         arkAutoDbBackupFolderUri,
                                         arkAutoDbBackupLastMs,
                                         arkLatestAutoDbBackup,
                                     ) {
                                         !arkViewModel.isDbBackupProtected(
                                             visibleArkState.walletId ?: activeWalletId,
                                         )
                                     },
                                 onCancelExits = { ids ->
                                     requireSpendAuth { arkViewModel.cancelUnilateralExits(ids) }
                                 },
                                 onPrepareClaim = { dest, ids, feeRate ->
                                     arkViewModel.prepareClaimExits(dest, ids, feeRate)
                                 },
                                   onExecuteClaim = {
                                       val confirmedPsbt =
                                           (arkViewModel.lifecycleState.value as?
                                               github.aeonbtc.ibiswallet.data.model.ArkLifecycleState.ClaimPreview)
                                               ?.psbtBase64
                                       requireSpendAuth {
                                           arkViewModel.executeClaimExits(
                                               expectedPsbtBase64 = confirmedPsbt ?: "",
                                          )
                                      }
                                  },
                                 onBoardAll = {
                                     if (isBoardingArkOnchain) return@ArkLifecycleScreen
                                     requireSpendAuth {
                                         isBoardingArkOnchain = true
                                         arkViewModel.boardOnchainAll { result ->
                                             isBoardingArkOnchain = false
                                              result.onFailure { err ->
                                                  scope.launch {
                                                      snackbarHostState.showSnackbar(
                                                          err.message
                                                              ?: arkBoardFailedGenericMessage,
                                                      )
                                                  }
                                              }
                                          }
                                      }
                                  },
                                  onBoardAmount = { amountSats ->
                                      if (isBoardingArkOnchain) return@ArkLifecycleScreen
                                      requireSpendAuth {
                                          isBoardingArkOnchain = true
                                          arkViewModel.boardOnchainAmount(amountSats) { result ->
                                              isBoardingArkOnchain = false
                                              result.onFailure { err ->
                                                  scope.launch {
                                                      snackbarHostState.showSnackbar(
                                                          err.message
                                                              ?: arkBoardFailedGenericMessage,
                                                      )
                                                  }
                                              }
                                         }
                                     }
                                 },
                                 recoverDestinationAddress = walletState.currentAddress,
                                 onEnsureRecoverAddress = { viewModel.getNewAddress() },
                                 onRecoverOnchain = {
                                      if (isRecoveringArkOnchain) return@ArkLifecycleScreen
                                      val dest = walletState.currentAddress?.trim().orEmpty()
                                      if (dest.isBlank()) {
                                          viewModel.getNewAddress()
                                          scope.launch {
                                              snackbarHostState.showSnackbar(
                                                  arkRecoverOnchainNeedL1AddressMessage,
                                              )
                                          }
                                          return@ArkLifecycleScreen
                                      }
                                      requireSpendAuth {
                                          val feeRate =
                                              ((feeEstimationState as? FeeEstimationResult.Success)
                                                  ?.estimates
                                                  ?.halfHourFee
                                                  ?: 2.0)
                                                  .toLong()
                                                  .coerceAtLeast(1L)
                                          arkViewModel.recoverOnchainDepositToLayer1(
                                              destinationAddress = dest,
                                              feeRateSatPerVb = feeRate,
                                          )
                                      }
                                  },
                                  onRecoverSelectedOnchain = { outpoints ->
                                      if (isRecoveringArkOnchain) return@ArkLifecycleScreen
                                      val dest = walletState.currentAddress?.trim().orEmpty()
                                      if (dest.isBlank()) {
                                          viewModel.getNewAddress()
                                          scope.launch {
                                              snackbarHostState.showSnackbar(
                                                  arkRecoverOnchainNeedL1AddressMessage,
                                              )
                                          }
                                          return@ArkLifecycleScreen
                                      }
                                      if (outpoints.isEmpty()) return@ArkLifecycleScreen
                                      requireSpendAuth {
                                          val feeRate =
                                              ((feeEstimationState as? FeeEstimationResult.Success)
                                                  ?.estimates
                                                  ?.halfHourFee
                                                  ?: 2.0)
                                                  .toLong()
                                                  .coerceAtLeast(1L)
                                          arkViewModel.recoverSelectedOnchainDeposits(
                                              vtxoOutpoints = outpoints,
                                              destinationAddress = dest,
                                              feeRateSatPerVb = feeRate,
                                          )
                                      }
                                  },
                                  isBoarding = isBoardingArkOnchain,
                                  isRecoveringOnchain = isRecoveringArkOnchain,
                                 onReset = { arkViewModel.resetLifecycleState() },
                                 onBack = { navController.popBackStack() },
                                 initialTab = lifecycleTab,
                                 unilateralExitUnavailable =
                                     arkViewModel.hasBip39Passphrase(walletState.activeWallet?.id) ||
                                         (visibleArkState.isConnected && !visibleArkState.onchainWalletOpen),
                            )
                       }
                 }
 
                 // Wallet selector overlay panel
                 if (isMainScreen) {
                     WalletSelectorPanel(
                        activeWallet = walletState.activeWallet,
                        wallets = filteredWallets,
                        expanded = walletSelectorExpanded,
                        onDismiss = { walletSelectorExpanded = false },
                        onSelectWallet = { walletId ->
                            requestWalletSelection(walletId)
                        },
                        onManageWallets = {
                            navController.navigate(Screen.ManageWallets.route)
                        },
                            onFullSync = { wallet ->
                             if (liquidViewModel.isLiquidEnabledForWallet(wallet.id)) {
                                 liquidViewModel.requestFullSync(wallet.id)
                             }
                              if (sparkViewModel.isSparkEnabledForWallet(wallet.id)) {
                                  sparkViewModel.refresh()
                              }
                              // Ark holds a single native session for the selected wallet only -
                              // never pull a background wallet in (it would evict the active one).
                              if (
                                  wallet.id == walletState.activeWallet?.id &&
                                  arkViewModel.isArkEnabledForWallet(wallet.id)
                              ) {
                                  arkViewModel.refresh()
                              }
                             if (
                                 wallet.derivationPath != "liquid_ct" &&
                                 wallet.walletKind != github.aeonbtc.ibiswallet.data.model.WalletKind.LIGHTNING_NODE
                             ) {
                                 viewModel.fullSync(wallet.id)
                             }
                         },
                         syncingWalletId = syncingWalletId,
                         lastFullSyncTimes = effectiveWalletLastFullSyncTimes,
                         dateFormat = balanceDateFormat,
                         layer2Enabled = isAnyLayer2Enabled,
                         liquidLayer2Enabled = isLayer2Enabled,
                         sparkLayer2Enabled = isSparkLayer2Enabled,
                         arkLayer2Enabled = isArkLayer2Enabled,
                         lightningNodeLayer2Enabled = isLightningNodeLayer2Enabled,
                         isLiquidEnabledForWallet = { walletId ->
                             liquidEnabledWallets[walletId]
                                 ?: liquidViewModel.isLiquidEnabledForWallet(walletId)
                         },
                         isSparkEnabledForWallet = { walletId ->
                             sparkEnabledWallets[walletId]
                                 ?: sparkViewModel.isSparkEnabledForWallet(walletId)
                         },
                         isArkEnabledForWallet = { walletId ->
                             arkEnabledWallets[walletId]
                                 ?: arkViewModel.isArkEnabledForWallet(walletId)
                         },
                         isLightningEnabledForWallet = { walletId ->
                             lightningEnabledWallets[walletId]
                                 ?: lightningNodeViewModel.isLightningNodeEnabledForWallet(walletId)
                         },
                         isLiquidWatchOnlyForWallet = { walletId ->
                             liquidViewModel.isLiquidWatchOnly(walletId)
                         },
                         lightningConfigForWallet = { walletId ->
                             lightningNodeViewModel.getConfig(walletId)
                         },
                         lightningConfigRevision = lightningConfigRevision,
                          onSetLiquidEnabledForWallet = { walletId, enabled ->
                              liquidViewModel.setLiquidEnabledForWallet(walletId, enabled)
                              if (enabled) {
                                  sparkViewModel.setSparkEnabledForWallet(walletId, false)
                                  arkViewModel.setArkEnabledForWallet(walletId, false)
                                  lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, false)
                              }
                              if (walletId == walletState.activeWallet?.id) {
                                  if (enabled) {
                                      // Stay on the same main-tab / swap rail when switching L2 provider.
                                      liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                      liquidViewModel.loadLiquidWallet(walletId)
                                      sparkViewModel.unloadSparkWallet()
                                      arkViewModel.unloadArkWallet()
                                      lightningNodeViewModel.unloadLightningWallet()
                                  } else {
                                      liquidViewModel.unloadLiquidWallet()
                                  }
                              }
                          },
                          onSetSparkEnabledForWallet = { walletId, enabled ->
                              sparkViewModel.setSparkEnabledForWallet(walletId, enabled)
                              if (enabled) {
                                  liquidViewModel.setLiquidEnabledForWallet(walletId, false)
                                  arkViewModel.setArkEnabledForWallet(walletId, false)
                                  lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, false)
                              }
                              if (walletId == walletState.activeWallet?.id) {
                                  if (enabled) {
                                      liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                      liquidViewModel.unloadLiquidWallet()
                                      arkViewModel.unloadArkWallet()
                                      lightningNodeViewModel.unloadLightningWallet()
                                      sparkViewModel.loadSparkWallet(walletId)
                                  } else {
                                      sparkViewModel.unloadSparkWallet()
                                  }
                              }
                          },
                          onSetArkEnabledForWallet = { walletId, enabled ->
                              arkViewModel.setArkEnabledForWallet(walletId, enabled)
                              if (enabled) {
                                  liquidViewModel.setLiquidEnabledForWallet(walletId, false)
                                  sparkViewModel.setSparkEnabledForWallet(walletId, false)
                                  lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, false)
                              }
                              if (walletId == walletState.activeWallet?.id) {
                                  if (enabled) {
                                      liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                      liquidViewModel.unloadLiquidWallet()
                                      sparkViewModel.unloadSparkWallet()
                                      lightningNodeViewModel.unloadLightningWallet()
                                  } else {
                                      arkViewModel.unloadArkWallet()
                                  }
                              }
                          },
                          onSetLightningEnabledForWallet = { walletId, enabled ->
                              lightningNodeViewModel.setLightningNodeEnabledForWallet(walletId, enabled)
                              if (enabled) {
                                  liquidViewModel.setLiquidEnabledForWallet(walletId, false)
                                  sparkViewModel.setSparkEnabledForWallet(walletId, false)
                                  arkViewModel.setArkEnabledForWallet(walletId, false)
                              }
                              if (walletId == walletState.activeWallet?.id) {
                                  if (enabled) {
                                      liquidViewModel.setActiveLayer(WalletLayer.LAYER2, walletId)
                                      liquidViewModel.unloadLiquidWallet()
                                      sparkViewModel.unloadSparkWallet()
                                      arkViewModel.unloadArkWallet()
                                      lightningNodeViewModel.loadLightningWallet(walletId)
                                  } else {
                                      lightningNodeViewModel.unloadLightningWallet()
                                  }
                              }
                          },
                         isWalletLockAvailable = isSecurityEnabled,
                        onSetWalletLocked = { walletId, locked ->
                            if (!locked) {
                                requestDisableWalletLock(walletId)
                            } else {
                                enableWalletLock(walletId)
                            }
                        },
                    )
                }

                if (scrimAlpha > 0f) {
                    // Fade everything below the layer switch pills. The switcher lives at the top
                    // of every swipeable main screen (48dp including its 4dp vertical inset), so
                    // leaving that band clear keeps the actual pill visible throughout the fade.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = if (isLayer2Available) 48.dp else 0.dp)
                            .background(DarkBackground.copy(alpha = scrimAlpha.coerceIn(0f, 1f))),
                    )
                }
            }
        }
    }
}

private fun isOnionHostUrl(url: String): Boolean =
    try {
        java.net.URI(url.trim()).host?.endsWith(".onion", ignoreCase = true) == true
    } catch (_: Exception) {
        url.contains(".onion", ignoreCase = true)
    }

/**
 * True when the endpoint speaks TLS. Ark URLs are scheme-qualified, so a bare host is treated
 * as https unless it is an onion service (whose http is wrapped in Tor, not plaintext).
 */
private fun usesSslScheme(
    url: String,
    onion: Boolean,
): Boolean =
    when (
        runCatching {
            java.net.URI(if ("://" in url) url.trim() else "https://$url").scheme?.lowercase()
        }.getOrNull()
    ) {
        "http" -> false
        "https" -> true
        else -> !onion
    }

@Composable
private fun FullSyncProgressDialog(
    walletName: String?,
    progress: SyncProgress?,
    title: String = "",
    accentColor: Color = BitcoinOrange,
    onCancel: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val current = progress?.current ?: 0UL
    val total = progress?.total ?: 0UL
    val status = progress?.status
    val dialogTitle = title.ifBlank { stringResource(R.string.loc_b2ef417b) }
    val statusText =
        when {
            current > 0UL && status?.startsWith("Scanned") == true -> stringResource(R.string.loc_fe7aca52)
            !status.isNullOrBlank() -> status
            else -> stringResource(R.string.loc_a999bfe2)
        }
    val countText =
        when {
            total > 0UL -> stringResource(R.string.wallet_full_sync_count_format, current.toString(), total.toString())
            current > 0UL -> stringResource(R.string.wallet_full_sync_scanned_format, current.toString())
            else -> null
        }

    Dialog(
        onDismissRequest = onClose,
        properties =
            DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth(0.9f)
                    .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = DarkSurface,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    color = accentColor,
                    modifier = Modifier.size(34.dp),
                    strokeWidth = 3.dp,
                )
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!walletName.isNullOrBlank()) {
                    Text(
                        text = walletName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                countText?.let {
                    Text(
                        text = it,
                        fontSize = 14.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalArrangement = Arrangement.Center,
                ) {
                    onCancel?.let { cancel ->
                        TextButton(
                            onClick = cancel,
                            modifier = Modifier.heightIn(min = 40.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.loc_51bac044),
                                color = ErrorRed,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = true,
                            )
                        }
                    }
                    IbisButton(
                        onClick = onClose,
                        modifier = Modifier.widthIn(min = 96.dp).heightIn(min = 40.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.loc_d2c0aec0),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ObserveDerivedWalletSnapshots(
    viewModel: WalletViewModel,
    liquidViewModel: LiquidViewModel? = null,
) {
    DisposableEffect(viewModel, liquidViewModel) {
        viewModel.acquireDerivedSnapshots()
        liquidViewModel?.acquireDerivedSnapshots()
        onDispose {
            viewModel.releaseDerivedSnapshots()
            liquidViewModel?.releaseDerivedSnapshots()
        }
    }
}

/** Best-effort epoch ms from Bark movement time strings (ISO / epoch). */
private fun parseArkHistoricalTimestampMillis(raw: String): Long? {
    val value = raw.trim()
    if (value.isEmpty()) return null
    value.toLongOrNull()?.takeIf { it > 0L }?.let { epoch ->
        return if (epoch < 1_000_000_000_000L) epoch * 1000L else epoch
    }
    runCatching {
        return java.time.Instant.parse(value).toEpochMilli()
    }
    runCatching {
        return java.time.OffsetDateTime.parse(value).toInstant().toEpochMilli()
    }
    return null
}

/** Live L1 view for Spark exit funding re-validation (spent/frozen/confirmed). */
private fun List<UtxoInfo>.toSparkExitLiveView(): List<SparkExitLiveUtxo> =
    map { utxo ->
        SparkExitLiveUtxo(
            outpoint = utxo.outpoint,
            isConfirmed = utxo.isConfirmed,
            isFrozen = utxo.isFrozen,
        )
    }

/**
 * Binds the SDK CPFP signer to the reviewed funding selection and wallet.
 * After process death the screen selection is empty while the repository
 * falls back to persisted inputs - the signer resolves the same fallback so
 * its expectations always match what the build actually funds with.
 */
private fun exitCpfpSigner(
    walletViewModel: WalletViewModel,
    sparkViewModel: SparkViewModel,
    funding: List<SparkExitFundingUtxo>,
): suspend (ByteArray) -> ByteArray {
    val effective = funding.ifEmpty { sparkViewModel.getPersistedExitFunding() }
    val expectedOutpoints = effective.map { "${it.txid}:${it.vout}".lowercase() }.toSet()
    val expectedScripts = effective.map { it.scriptPubkeyHex.lowercase() }.toSet()
    // Snapshot the active wallet id now (pre-spend-auth UI thread is fine for
    // a read); the repository re-checks it on the IO thread at sign time.
    val expectedWalletId = walletViewModel.getActiveWalletIdForExit()
    return { psbtBytes ->
        walletViewModel.signExitCpfpPsbt(psbtBytes, expectedOutpoints, expectedScripts, expectedWalletId)
    }
}
