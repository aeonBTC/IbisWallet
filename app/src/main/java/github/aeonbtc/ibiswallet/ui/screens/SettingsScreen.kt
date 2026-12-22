
package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CurrencyBitcoin
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuBoxScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.BtcPriceService
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.ArkEsploraPreset
import github.aeonbtc.ibiswallet.localization.AppLocale
import github.aeonbtc.ibiswallet.tor.TorStatus
import github.aeonbtc.ibiswallet.tor.formatTorBootstrappingLabel
import github.aeonbtc.ibiswallet.ui.components.ArkMarkIcon
import github.aeonbtc.ibiswallet.ui.components.BalanceDateFormatDropdown
import github.aeonbtc.ibiswallet.ui.components.CompactDropdownField
import github.aeonbtc.ibiswallet.ui.components.DropdownOptionText
import github.aeonbtc.ibiswallet.ui.components.IbisDropdownMenuItem
import github.aeonbtc.ibiswallet.ui.components.IbisFieldDefaults
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.LanguageDropdown
import github.aeonbtc.ibiswallet.ui.components.SparkAsteriskIcon
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.components.ThemeModeDropdown
import github.aeonbtc.ibiswallet.ui.components.TorStatusIndicator
import github.aeonbtc.ibiswallet.ui.components.TypefaceDropdown
import github.aeonbtc.ibiswallet.ui.theme.ArkRust
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisMotion
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.LightningYellow
import github.aeonbtc.ibiswallet.ui.theme.LiquidTeal
import github.aeonbtc.ibiswallet.ui.theme.SparkPurple
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TorPurple
import github.aeonbtc.ibiswallet.util.ArkEndpointValidator
import github.aeonbtc.ibiswallet.util.DustPolicy
import github.aeonbtc.ibiswallet.util.ServerUrlValidator
import github.aeonbtc.ibiswallet.util.WalletNotificationDeliveryState
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(
    currentDenomination: String = SecureStorage.DENOMINATION_BTC,
    onDenominationChange: (String) -> Unit = {},
    currentAppLocale: AppLocale = AppLocale.ENGLISH,
    onAppLocaleChange: (AppLocale) -> Unit = {},
    spendUnconfirmed: Boolean = true,
    onSpendUnconfirmedChange: (Boolean) -> Unit = {},
    rbfEnabled: Boolean = true,
    onRbfEnabledChange: (Boolean) -> Unit = {},
    requireCoinControl: Boolean = false,
    onRequireCoinControlChange: (Boolean) -> Unit = {},
    consolidateChange: Boolean = false,
    onConsolidateChangeChange: (Boolean) -> Unit = {},
    dustMaxSats: Long = 1000L,
    onDustMaxSatsChange: (Long) -> Unit = {},
    dustProtectionEnabled: Boolean = true,
    onDustProtectionEnabledChange: (Boolean) -> Unit = {},
    payjoinEnabled: Boolean = true,
    onPayjoinEnabledChange: (Boolean) -> Unit = {},
    walletNotificationsEnabled: Boolean = false,
    walletNotificationDeliveryState: WalletNotificationDeliveryState =
        WalletNotificationDeliveryState.APP_DISABLED,
    onWalletNotificationsEnabledChange: (Boolean) -> Unit = {},
    foregroundConnectivityEnabled: Boolean = false,
    onForegroundConnectivityEnabledChange: (Boolean) -> Unit = {},
    nfcEnabled: Boolean = true,
    onNfcEnabledChange: (Boolean) -> Unit = {},
    hasNfcHardware: Boolean = false,
    isSystemNfcEnabled: Boolean = false,
    supportsNfcBroadcast: Boolean = false,
    currentFeeSource: String = SecureStorage.FEE_SOURCE_OFF,
    onFeeSourceChange: (String) -> Unit = {},
    customFeeSourceUrl: String = "",
    onCustomFeeSourceUrlSave: (String) -> Unit = {},
    currentPriceSource: String = SecureStorage.PRICE_SOURCE_OFF,
    onPriceSourceChange: (String) -> Unit = {},
    currentPriceCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    onPriceCurrencyChange: (String) -> Unit = {},
    historicalTxFiatEnabled: Boolean = false,
    onHistoricalTxFiatEnabledChange: (Boolean) -> Unit = {},
    currentMempoolServer: String = SecureStorage.MEMPOOL_SPACE,
    onMempoolServerChange: (String) -> Unit = {},
    customMempoolUrl: String = "",
    onCustomMempoolUrlSave: (String) -> Unit = {},
    currentSwipeMode: String = SecureStorage.SWIPE_MODE_DISABLED,
    onSwipeModeChange: (String) -> Unit = {},
    currentBalanceDateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    onBalanceDateFormatChange: (String) -> Unit = {},
    currentThemeMode: String = SecureStorage.THEME_MODE_DARK,
    onThemeModeChange: (String) -> Unit = {},
    currentTypeface: String = SecureStorage.TYPEFACE_SYSTEM,
    onTypefaceChange: (String) -> Unit = {},
    torStatus: TorStatus = TorStatus.DISCONNECTED,
    torBootstrapProgress: Int? = null,
    onOpenBitcoinElectrum: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
        // Header
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.loc_cdfc6e09),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.loc_1c33c293),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        val isSats = currentDenomination == SecureStorage.DENOMINATION_SATS

        val walletNotificationsSubtitle =
            when (walletNotificationDeliveryState) {
                WalletNotificationDeliveryState.PERMISSION_REQUIRED ->
                    stringResource(R.string.wallet_notifications_subtitle_permission_required)
                WalletNotificationDeliveryState.SYSTEM_DISABLED ->
                    stringResource(R.string.wallet_notifications_subtitle_android_blocked)
                else ->
                    stringResource(R.string.wallet_notifications_subtitle_default)
            }
        val walletNotificationsSubtitleColor =
            when (walletNotificationDeliveryState) {
                WalletNotificationDeliveryState.PERMISSION_REQUIRED,
                WalletNotificationDeliveryState.SYSTEM_DISABLED,
                -> ErrorRed
                else -> TextSecondary
            }
        val nfcSubtitle =
            when {
                !hasNfcHardware -> stringResource(R.string.loc_3e2ca137)
                !isSystemNfcEnabled -> stringResource(R.string.loc_e762ab0b)
                !supportsNfcBroadcast -> stringResource(R.string.loc_03cc7c45)
                else -> stringResource(R.string.loc_7e8f0b30)
            }

        // ── Display ──
        SettingsSectionCard(
            sectionId = "layer1_display",
            icon = Icons.Default.DisplaySettings,
            title = stringResource(R.string.settings_general_section_display),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onDenominationChange(
                                if (!isSats) {
                                    SecureStorage.DENOMINATION_SATS
                                } else {
                                    SecureStorage.DENOMINATION_BTC
                                },
                            )
                        },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.CurrencyBitcoin,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = if (isSats) stringResource(R.string.loc_33b64233) else "BTC",
                        subtitle = if (isSats) {
                            stringResource(R.string.loc_d654b827)
                        } else {
                            stringResource(R.string.loc_781eebac)
                        },
                    )
                }
                SquareToggle(
                    checked = isSats,
                    onCheckedChange = { useSats ->
                        onDenominationChange(
                            if (useSats) {
                                SecureStorage.DENOMINATION_SATS
                            } else {
                                SecureStorage.DENOMINATION_BTC
                            },
                        )
                    },
                    checkedColor = BitcoinOrange,
                    uncheckedColor = BitcoinOrange.copy(alpha = 0.18f),
                    uncheckedBorderColor = BitcoinOrange,
                    uncheckedThumbColor = BitcoinOrange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingsLabeledControl(
                icon = Icons.Default.Palette,
                label = stringResource(R.string.settings_theme_title),
            ) {
                ThemeModeDropdown(
                    currentThemeMode = currentThemeMode,
                    onThemeModeSelected = onThemeModeChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingsLabeledControl(
                icon = Icons.Default.Schedule,
                label = stringResource(R.string.settings_balance_date_format_title),
            ) {
                BalanceDateFormatDropdown(
                    currentFormat = currentBalanceDateFormat,
                    onFormatSelected = onBalanceDateFormatChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingsLabeledControl(
                icon = Icons.Default.Language,
                label = stringResource(R.string.settings_language_title),
            ) {
                LanguageDropdown(
                    currentLocale = currentAppLocale,
                    onLocaleSelected = onAppLocaleChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingsLabeledControl(
                icon = Icons.Default.TextFields,
                label = stringResource(R.string.settings_typeface_title),
            ) {
                TypefaceDropdown(
                    currentTypeface = currentTypeface,
                    onTypefaceSelected = onTypefaceChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            SettingsLabeledControl(
                icon = Icons.Default.SwapHoriz,
                label = stringResource(R.string.loc_db88d4ce),
            ) {
                SwipeModeDropdown(
                    currentMode = currentSwipeMode,
                    onModeSelected = onSwipeModeChange,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Transactions ──
        SettingsSectionCard(
            sectionId = "layer1_transactions",
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            title = stringResource(R.string.settings_general_section_transactions),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSpendUnconfirmedChange(!spendUnconfirmed) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.loc_0708218f),
                        subtitle = stringResource(R.string.loc_35cb0c66),
                    )
                }
                SquareToggle(
                    checked = spendUnconfirmed,
                    onCheckedChange = onSpendUnconfirmedChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRbfEnabledChange(!rbfEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.settings_rbf_title),
                        subtitle = stringResource(R.string.settings_rbf_subtitle),
                    )
                }
                SquareToggle(
                    checked = rbfEnabled,
                    onCheckedChange = onRbfEnabledChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRequireCoinControlChange(!requireCoinControl) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.settings_require_coin_control_title),
                        subtitle = stringResource(R.string.settings_require_coin_control_subtitle),
                    )
                }
                SquareToggle(
                    checked = requireCoinControl,
                    onCheckedChange = onRequireCoinControlChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onConsolidateChangeChange(!consolidateChange) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CallMerge,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.settings_consolidate_change_title),
                        subtitle = stringResource(R.string.settings_consolidate_change_subtitle),
                    )
                }
                SquareToggle(
                    checked = consolidateChange,
                    onCheckedChange = onConsolidateChangeChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPayjoinEnabledChange(!payjoinEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Handshake,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.settings_payjoin_title),
                        subtitle = stringResource(R.string.settings_payjoin_subtitle),
                    )
                }
                SquareToggle(
                    checked = payjoinEnabled,
                    onCheckedChange = onPayjoinEnabledChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDustProtectionEnabledChange(!dustProtectionEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.settings_dust_protection_title),
                        subtitle = stringResource(R.string.settings_dust_protection_subtitle),
                    )
                }
                SquareToggle(
                    checked = dustProtectionEnabled,
                    onCheckedChange = onDustProtectionEnabledChange,
                )
            }

            if (dustProtectionEnabled) {
                Spacer(modifier = Modifier.height(8.dp))

                DustThresholdDropdown(
                    currentMaxSats = dustMaxSats,
                    onMaxSatsSelected = onDustMaxSatsChange,
                    modifier = Modifier.padding(start = SUB_SETTING_START_INDENT),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Connectivity ──
        SettingsSectionCard(
            sectionId = "layer1_connectivity",
            icon = Icons.Default.Wifi,
            title = stringResource(R.string.settings_general_section_connectivity),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onWalletNotificationsEnabledChange(!walletNotificationsEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.wallet_notifications_title),
                        subtitle = walletNotificationsSubtitle,
                        subtitleColor = walletNotificationsSubtitleColor,
                    )
                }
                SquareToggle(
                    checked = walletNotificationsEnabled,
                    onCheckedChange = onWalletNotificationsEnabledChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onForegroundConnectivityEnabledChange(!foregroundConnectivityEnabled) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.foreground_connectivity_title),
                        subtitle = stringResource(R.string.foreground_connectivity_subtitle),
                    )
                }
                SquareToggle(
                    checked = foregroundConnectivityEnabled,
                    onCheckedChange = onForegroundConnectivityEnabledChange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (hasNfcHardware) {
                                Modifier.clickable { onNfcEnabledChange(!nfcEnabled) }
                            } else {
                                Modifier
                            },
                        ),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Default.Sensors,
                        contentDescription = null,
                        tint = if (hasNfcHardware) BitcoinOrange else TextSecondary.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    ToggleOptionText(
                        title = stringResource(R.string.loc_ccb38171),
                        subtitle = nfcSubtitle,
                        titleColor = if (hasNfcHardware) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            TextSecondary.copy(alpha = 0.4f)
                        },
                        subtitleColor = if (hasNfcHardware) TextSecondary else TextSecondary.copy(alpha = 0.4f),
                    )
                }
                SquareToggle(
                    checked = if (hasNfcHardware) nfcEnabled else false,
                    onCheckedChange = if (hasNfcHardware) onNfcEnabledChange else { _ -> },
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── External Services ──
        SettingsSectionCard(
            sectionId = "layer1_services",
            icon = Icons.Default.Public,
            title = stringResource(R.string.loc_23c9f3ad),
        ) {
            SettingsLabeledControl(
                icon = Icons.Default.Speed,
                label = stringResource(R.string.loc_31ab2a4e),
            ) {
                FeeSourceDropdown(
                    currentSource = currentFeeSource,
                    customUrl = customFeeSourceUrl,
                    torStatus = torStatus,
                    torBootstrapProgress = torBootstrapProgress,
                    onSourceSelected = onFeeSourceChange,
                    onCustomSave = onCustomFeeSourceUrlSave,
                )
            }

            val feeSourceNeedsTor =
                currentFeeSource == SecureStorage.FEE_SOURCE_MEMPOOL_ONION ||
                    currentFeeSource == SecureStorage.FEE_SOURCE_RBITCOIN_ONION
            if (feeSourceNeedsTor) {
                TorStatusIndicator(
                    torStatus = torStatus,
                    modifier = Modifier.padding(start = 28.dp, top = 4.dp),
                    bootstrapProgress = torBootstrapProgress,
                )
            }

            Spacer(modifier = Modifier.height(if (feeSourceNeedsTor) IbisSpacing.Md else IbisSpacing.Lg))

            SettingsLabeledControl(
                icon = Icons.Default.Explore,
                label = stringResource(R.string.loc_a688468b),
            ) {
                MempoolServerDropdown(
                    currentServer = currentMempoolServer,
                    customUrl = customMempoolUrl,
                    torStatus = torStatus,
                    torBootstrapProgress = torBootstrapProgress,
                    onServerSelected = onMempoolServerChange,
                    onCustomSave = onCustomMempoolUrlSave,
                )
            }

            Spacer(modifier = Modifier.height(IbisSpacing.Lg))

            SettingsLabeledControl(
                icon = Icons.Default.AttachMoney,
                label = stringResource(R.string.loc_00a426f8),
            ) {
                PriceSourceDropdown(
                    currentSource = currentPriceSource,
                    onSourceSelected = onPriceSourceChange,
                )
            }

            val historicalTxFiatSupported = SecureStorage.supportsHistoricalTxFiatPricing(currentPriceSource)

            if (currentPriceSource != SecureStorage.PRICE_SOURCE_OFF) {
                // Both rows belong to the price source control above (label at icon 20 + gap 8 = 28),
                // so they step in once more and share the same indent as each other.
                val nestedIndent = 28.dp + IbisSpacing.Lg

                Spacer(modifier = Modifier.height(IbisSpacing.Sm))

                Box(modifier = Modifier.fillMaxWidth().padding(start = nestedIndent)) {
                    PriceCurrencyDropdown(
                        currentSource = currentPriceSource,
                        currentCurrency = currentPriceCurrency,
                        onCurrencySelected = onPriceCurrencyChange,
                    )
                }

                if (historicalTxFiatSupported) {
                    // Same gap as the one between the two dropdowns so the group keeps one rhythm.
                    Spacer(modifier = Modifier.height(IbisSpacing.Sm))

                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onHistoricalTxFiatEnabledChange(!historicalTxFiatEnabled) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ToggleOptionText(
                            title = stringResource(R.string.historical_tx_fiat_title),
                            subtitle = stringResource(R.string.historical_tx_fiat_subtitle),
                            modifier = Modifier.weight(1f).padding(start = nestedIndent),
                        )
                        SquareToggle(
                            checked = historicalTxFiatEnabled,
                            onCheckedChange = onHistoricalTxFiatEnabledChange,
                        )
                    }

                    if (currentPriceSource == SecureStorage.PRICE_SOURCE_YADIO) {
                        Text(
                            text = stringResource(R.string.historical_tx_fiat_yadio_limit_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = BitcoinOrange,
                            textAlign = TextAlign.Start,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = nestedIndent, top = IbisSpacing.Xs),
                        )
                    }
                }
            }

            if (currentPriceSource == SecureStorage.PRICE_SOURCE_MEMPOOL_ONION) {
                TorStatusIndicator(
                    torStatus = torStatus,
                    modifier = Modifier.padding(start = 28.dp, top = 4.dp),
                    bootstrapProgress = torBootstrapProgress,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            HorizontalDivider(color = BorderColor.copy(alpha = 0.45f))

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenBitcoinElectrum),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.loc_a39dd5c6),
                    style = TextStyle(fontSize = 15.sp),
                    color = TextPrimary,
                    modifier =
                        Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = stringResource(R.string.loc_2a54f889),
                    tint = BitcoinOrange,
                    modifier =
                        Modifier
                            .padding(end = 8.dp)
                            .size(20.dp),
                )
            }
        }


        Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun Layer2OptionsScreen(
    liquidEnabled: Boolean = false,
    onLiquidEnabledChange: (Boolean) -> Unit = {},
    sparkEnabled: Boolean = false,
    onSparkEnabledChange: (Boolean) -> Unit = {},
    arkEnabled: Boolean = false,
    onArkEnabledChange: (Boolean) -> Unit = {},
    lightningNodeEnabled: Boolean = false,
    onLightningNodeEnabledChange: (Boolean) -> Unit = {},
    onOpenLightningNodeConnection: () -> Unit = {},
    currentDenomination: String = SecureStorage.DENOMINATION_BTC,
    onDenominationChange: (String) -> Unit = {},
    currentSideSwapApiSource: String = SecureStorage.SIDESWAP_API_DISABLED,
    onSideSwapApiSourceChange: (String) -> Unit = {},
    currentLiquidExplorer: String = SecureStorage.LIQUID_EXPLORER_DISABLED,
    onLiquidExplorerChange: (String) -> Unit = {},
    customLiquidExplorerUrl: String = "",
    onCustomLiquidExplorerUrlSave: (String) -> Unit = {},
    currentArkEsploraUrl: String = "",
    onArkEsploraUrlChange: (String) -> Unit = {},
    currentArkServerUrl: String = "",
    customArkEsploraUrl: String = "",
    onCustomArkEsploraUrlSave: (String) -> Unit = {},
    currentArkExplorer: String = SecureStorage.ARK_EXPLORER_RBITCOIN,
    onArkExplorerChange: (String) -> Unit = {},
    customArkExplorerUrl: String = "",
    onCustomArkExplorerUrlSave: (String) -> Unit = {},
    layer2TorStatus: TorStatus = TorStatus.DISCONNECTED,
    layer2TorBootstrapProgress: Int? = null,
    onOpenLiquidElectrum: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val layer2Enabled = liquidEnabled || sparkEnabled || arkEnabled || lightningNodeEnabled
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.loc_cdfc6e09),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.loc_2f73501f),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Layer2DisplayCard(
            layer2Enabled = layer2Enabled,
            currentDenomination = currentDenomination,
            onDenominationChange = onDenominationChange,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Layer2OptionsCard(
            liquidEnabled = liquidEnabled,
            onLiquidEnabledChange = onLiquidEnabledChange,
            sparkEnabled = sparkEnabled,
            onSparkEnabledChange = onSparkEnabledChange,
            arkEnabled = arkEnabled,
            onArkEnabledChange = onArkEnabledChange,
            lightningNodeEnabled = lightningNodeEnabled,
            onLightningNodeEnabledChange = onLightningNodeEnabledChange,
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (lightningNodeEnabled) {
            LightningNodeConnectionCard(onOpenLightningNodeConnection)
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (arkEnabled) {
            ArkExternalServicesCard(
                currentArkEsploraUrl = currentArkEsploraUrl,
                onArkEsploraUrlChange = onArkEsploraUrlChange,
                currentArkServerUrl = currentArkServerUrl,
                customArkEsploraUrl = customArkEsploraUrl,
                onCustomArkEsploraUrlSave = onCustomArkEsploraUrlSave,
                currentArkExplorer = currentArkExplorer,
                onArkExplorerChange = onArkExplorerChange,
                customArkExplorerUrl = customArkExplorerUrl,
                onCustomArkExplorerUrlSave = onCustomArkExplorerUrlSave,
                layer2TorStatus = layer2TorStatus,
                layer2TorBootstrapProgress = layer2TorBootstrapProgress,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (liquidEnabled) {
            Layer2ExternalServicesCard(
                currentSideSwapApiSource = currentSideSwapApiSource,
                onSideSwapApiSourceChange = onSideSwapApiSourceChange,
                currentLiquidExplorer = currentLiquidExplorer,
                onLiquidExplorerChange = onLiquidExplorerChange,
                customLiquidExplorerUrl = customLiquidExplorerUrl,
                onCustomLiquidExplorerUrlSave = onCustomLiquidExplorerUrlSave,
                layer2TorStatus = layer2TorStatus,
                layer2TorBootstrapProgress = layer2TorBootstrapProgress,
                onOpenLiquidElectrum = onOpenLiquidElectrum,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun LightningNodeConnectionCard(onOpenConnection: () -> Unit) {
    SettingsStaticCard(
        title = stringResource(R.string.ln_node_connection_title),
    ) {
        IbisPrimaryButton(
            onClick = onOpenConnection,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            accentColor = BitcoinOrange,
        ) {
            Text(stringResource(R.string.ln_node_setup_connection))
        }
    }
}

@Composable
private fun Layer2OptionsCard(
    liquidEnabled: Boolean,
    onLiquidEnabledChange: (Boolean) -> Unit,
    sparkEnabled: Boolean,
    onSparkEnabledChange: (Boolean) -> Unit,
    arkEnabled: Boolean,
    onArkEnabledChange: (Boolean) -> Unit,
    lightningNodeEnabled: Boolean,
    onLightningNodeEnabledChange: (Boolean) -> Unit,
) {
    SettingsStaticCard(
        title = stringResource(R.string.protocols_title),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleOptionText(
                title = stringResource(R.string.ln_node_pill_label),
                subtitle = stringResource(R.string.settings_lightning_subtitle),
                titleColor = TextPrimary,
                subtitleColor = TextSecondary,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = LightningYellow,
                        modifier = Modifier.size(20.dp),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            SquareToggle(
                checked = lightningNodeEnabled,
                onCheckedChange = onLightningNodeEnabledChange,
                checkedColor = LightningYellow,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleOptionText(
                title = stringResource(R.string.ark_title),
                subtitle = stringResource(R.string.settings_ark_subtitle),
                titleColor = TextPrimary,
                subtitleColor = TextSecondary,
                icon = {
                    ArkMarkIcon(
                        tint = ArkRust,
                        modifier = Modifier.size(20.dp),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            SquareToggle(
                checked = arkEnabled,
                onCheckedChange = onArkEnabledChange,
                checkedColor = ArkRust,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleOptionText(
                title = stringResource(R.string.loc_85f5955f),
                subtitle = stringResource(R.string.settings_spark_subtitle),
                titleColor = TextPrimary,
                subtitleColor = TextSecondary,
                icon = {
                    SparkAsteriskIcon(
                        tint = SparkPurple,
                        modifier = Modifier.size(20.dp),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            SquareToggle(
                checked = sparkEnabled,
                onCheckedChange = onSparkEnabledChange,
                checkedColor = SparkPurple,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleOptionText(
                title = stringResource(R.string.loc_22236665),
                subtitle = stringResource(R.string.loc_f1af1b9c),
                titleColor = TextPrimary,
                icon = {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = null,
                        tint = LiquidTeal,
                        modifier = Modifier.size(20.dp),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            SquareToggle(
                checked = liquidEnabled,
                onCheckedChange = onLiquidEnabledChange,
                checkedColor = LiquidTeal,
            )
        }
    }
}

@Composable
private fun Layer2DisplayCard(
    layer2Enabled: Boolean,
    currentDenomination: String,
    onDenominationChange: (String) -> Unit,
) {
    val isSats = currentDenomination == SecureStorage.DENOMINATION_SATS

    SettingsStaticCard(
        title = stringResource(R.string.settings_general_section_display),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .then(
                        if (layer2Enabled) {
                            Modifier.clickable {
                                onDenominationChange(
                                    if (!isSats) {
                                        SecureStorage.DENOMINATION_SATS
                                    } else {
                                        SecureStorage.DENOMINATION_BTC
                                    },
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Default.CurrencyBitcoin,
                    contentDescription = null,
                    tint = BitcoinOrange,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                ToggleOptionText(
                    title = if (isSats) stringResource(R.string.loc_33b64233) else "BTC",
                    subtitle = if (isSats) {
                        stringResource(R.string.loc_eda2a508)
                    } else {
                        stringResource(R.string.loc_e0230c8c)
                    },
                )
            }
            SquareToggle(
                checked = isSats,
                onCheckedChange = { useSats ->
                    onDenominationChange(
                        if (useSats) {
                            SecureStorage.DENOMINATION_SATS
                        } else {
                            SecureStorage.DENOMINATION_BTC
                        },
                    )
                },
                enabled = layer2Enabled,
                checkedColor = BitcoinOrange,
                uncheckedColor = BitcoinOrange.copy(alpha = 0.18f),
                uncheckedBorderColor = BitcoinOrange,
                uncheckedThumbColor = BitcoinOrange,
            )
        }
    }
}

@Composable
private fun ArkExternalServicesCard(
    currentArkEsploraUrl: String,
    onArkEsploraUrlChange: (String) -> Unit,
    currentArkServerUrl: String,
    customArkEsploraUrl: String,
    onCustomArkEsploraUrlSave: (String) -> Unit,
    currentArkExplorer: String,
    onArkExplorerChange: (String) -> Unit,
    customArkExplorerUrl: String,
    onCustomArkExplorerUrlSave: (String) -> Unit,
    layer2TorStatus: TorStatus,
    layer2TorBootstrapProgress: Int? = null,
) {
    val arkEsploraNeedsTor = settingsIsOnionUrl(currentArkEsploraUrl)
    SettingsStaticCard(
        title = stringResource(R.string.settings_ark_external_services_title),
    ) {
        SettingsLabeledControl(
            icon = Icons.Default.Explore,
            label = stringResource(R.string.ark_explorer_title),
        ) {
            ArkExplorerDropdown(
                currentExplorer = currentArkExplorer,
                customUrl = customArkExplorerUrl,
                torStatus = layer2TorStatus,
                torBootstrapProgress = layer2TorBootstrapProgress,
                onExplorerSelected = onArkExplorerChange,
                onCustomSave = onCustomArkExplorerUrlSave,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingsLabeledControl(
            icon = Icons.Default.Public,
            label = stringResource(R.string.ark_connection_esplora_label),
        ) {
            ArkEsploraDropdown(
                currentUrl = currentArkEsploraUrl,
                customUrl = customArkEsploraUrl,
                aspUrl = currentArkServerUrl,
                torStatus = layer2TorStatus,
                torBootstrapProgress = layer2TorBootstrapProgress,
                onPresetSelected = onArkEsploraUrlChange,
                onCustomSave = onCustomArkEsploraUrlSave,
            )
        }
        if (arkEsploraNeedsTor) {
            TorStatusIndicator(
                torStatus = layer2TorStatus,
                modifier = Modifier.padding(top = 4.dp),
                bootstrapProgress = layer2TorBootstrapProgress,
            )
        }
    }
}

private fun arkEsploraValidationMessage(
    raw: String,
    aspUrl: String,
    invalid: String,
    httpsRequired: String,
    onionScheme: String,
    networkMismatch: String,
): String? {
    val normalized = ArkEndpointValidator.normalize(raw)
    val reason = ArkEndpointValidator.validate(normalized)
    if (reason != null) {
        return when (reason) {
            "Clearnet URL must use https://" -> httpsRequired
            "Onion URL must use http:// or https://" -> onionScheme
            else -> invalid
        }
    }
    return ArkEndpointValidator.validatePair(aspUrl, normalized)?.let { networkMismatch }
}

@Composable
private fun Layer2ExternalServicesCard(
    currentSideSwapApiSource: String,
    onSideSwapApiSourceChange: (String) -> Unit,
    currentLiquidExplorer: String,
    onLiquidExplorerChange: (String) -> Unit,
    customLiquidExplorerUrl: String,
    onCustomLiquidExplorerUrlSave: (String) -> Unit,
    layer2TorStatus: TorStatus,
    layer2TorBootstrapProgress: Int? = null,
    onOpenLiquidElectrum: () -> Unit,
) {
    SettingsStaticCard(
        title = stringResource(R.string.loc_64f10f32),
    ) {
        SettingsLabeledControl(
            icon = Icons.Default.Hub,
            label = stringResource(R.string.loc_799c4cd6),
        ) {
            SideSwapApiSourceDropdown(
                currentSource = currentSideSwapApiSource,
                onSourceSelected = onSideSwapApiSourceChange,
            )
        }

        if (currentSideSwapApiSource == SecureStorage.SIDESWAP_API_TOR) {
            TorStatusIndicator(
                torStatus = layer2TorStatus,
                modifier = Modifier.padding(start = 28.dp, top = 4.dp),
                bootstrapProgress = layer2TorBootstrapProgress,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        SettingsLabeledControl(
            icon = Icons.Default.TravelExplore,
            label = stringResource(R.string.loc_a688468b),
        ) {
            LiquidExplorerDropdown(
                currentExplorer = currentLiquidExplorer,
                customUrl = customLiquidExplorerUrl,
                torStatus = layer2TorStatus,
                torBootstrapProgress = layer2TorBootstrapProgress,
                onExplorerSelected = onLiquidExplorerChange,
                onCustomSave = onCustomLiquidExplorerUrlSave,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        HorizontalDivider(color = BorderColor.copy(alpha = 0.45f))

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenLiquidElectrum),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.loc_c7185189),
                style = TextStyle(fontSize = 15.sp),
                color = TextPrimary,
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = stringResource(R.string.loc_1c1151e0),
                tint = BitcoinOrange,
                modifier =
                    Modifier
                        .padding(end = 8.dp)
                        .size(20.dp),
            )
        }
    }
}

/**
 * Data class for mempool server options
 */
private data class MempoolServerOption(
    val id: String,
    val name: String,
    val description: String,
)

@Composable
private fun MempoolServerDropdown(
    currentServer: String,
    customUrl: String,
    torStatus: TorStatus,
    torBootstrapProgress: Int? = null,
    onServerSelected: (String) -> Unit,
    onCustomSave: (String) -> Unit,
) {
    val context = LocalContext.current
    val isMempoolOnion = currentServer == SecureStorage.MEMPOOL_ONION
    val isMempool = currentServer == SecureStorage.MEMPOOL_SPACE || isMempoolOnion
    val selectionKey = if (isMempool) SecureStorage.MEMPOOL_SPACE else currentServer
    val mempoolDescription = clearnetOrTorLabel()
    val serverOptions =
        listOf(
            MempoolServerOption(
                id = SecureStorage.MEMPOOL_DISABLED,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_bcc5378e),
            ),
            MempoolServerOption(
                id = SecureStorage.MEMPOOL_SPACE,
                name = "mempool.space",
                description = mempoolDescription,
            ),
            MempoolServerOption(
                id = SecureStorage.MEMPOOL_CUSTOM,
                name = stringResource(R.string.loc_c032eff3),
                description = stringResource(R.string.loc_b3694f7f),
            ),
        )

    val selectedOption = serverOptions.find { it.id == selectionKey } ?: serverOptions.first()

    CustomUrlDropdownBox(
        isCustom = currentServer == SecureStorage.MEMPOOL_CUSTOM,
        closedLabel = selectedOption.name,
        customUrl = customUrl,
        torStatus = torStatus,
        torBootstrapProgress = torBootstrapProgress,
        showTorStatus = false,
        fieldTrailingContent =
            if (isMempool) {
                {
                    InlineTorToggle(
                        checked = isMempoolOnion,
                        onCheckedChange = { enabled ->
                            onServerSelected(
                                if (enabled) {
                                    SecureStorage.MEMPOOL_ONION
                                } else {
                                    SecureStorage.MEMPOOL_SPACE
                                },
                            )
                        },
                    )
                }
            } else {
                null
            },
        accent = BitcoinOrange,
        validate = { ServerUrlValidator.validate(it, context) },
        normalize = { ServerUrlValidator.normalize(it) },
        onSave = onCustomSave,
    ) { closeMenu ->
        serverOptions.forEach { option ->
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = option.name,
                        subtitle = option.description,
                        selected = option.id == selectionKey,
                    )
                },
                onClick = {
                    onServerSelected(
                        if (option.id == SecureStorage.MEMPOOL_SPACE && isMempoolOnion) {
                            SecureStorage.MEMPOOL_ONION
                        } else {
                            option.id
                        },
                    )
                    closeMenu()
                },
                leadingIcon = {
                    if (option.id == selectionKey) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = BitcoinOrange,
                        )
                    }
                },
                twoLine = true,
            )
        }
    }
}
private data class SwipeModeOption(
    val id: String,
    val name: String,
    val description: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DustThresholdDropdown(
    currentMaxSats: Long,
    onMaxSatsSelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val isCustomValue = currentMaxSats !in DustPolicy.MAX_DUST_OPTIONS_SATS
    var customSelected by remember(currentMaxSats) { mutableStateOf(isCustomValue) }
    var customDraft by remember(currentMaxSats) {
        mutableStateOf(if (isCustomValue) currentMaxSats.toString() else "")
    }
    var customError by remember(currentMaxSats) { mutableStateOf(false) }
    var customSaved by remember(currentMaxSats) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.settings_dust_threshold_title),
                style = TextStyle(fontSize = 13.sp),
                color = TextSecondary,
                modifier = Modifier.weight(1f),
            )
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.width(DUST_THRESHOLD_FIELD_WIDTH),
            ) {
                DustThresholdAnchor(
                    customSelected = customSelected,
                    currentMaxSats = currentMaxSats,
                    customDraft = customDraft,
                    customError = customError,
                    customSaved = customSaved,
                    expanded = expanded,
                    onDraftChange = { input ->
                        customDraft = input.filter { it.isDigit() }.take(CUSTOM_DUST_MAX_DIGITS)
                        customError = false
                        customSaved = false
                    },
                    onSave = {
                        val sats = customDraft.toLongOrNull()
                        if (sats != null && sats in 1L..DustPolicy.MAX_CUSTOM_DUST_SATS) {
                            customError = false
                            customSaved = true
                            onMaxSatsSelected(sats)
                        } else {
                            customError = true
                            customSaved = false
                        }
                    },
                    scope = this,
                )
                DustThresholdMenu(
                    expanded = expanded,
                    customSelected = customSelected,
                    currentMaxSats = currentMaxSats,
                    onDismiss = { expanded = false },
                    onPreset = { sats ->
                        customSelected = false
                        onMaxSatsSelected(sats)
                        expanded = false
                    },
                    onCustom = {
                        if (customDraft.isEmpty()) customDraft = currentMaxSats.toString()
                        customSelected = true
                        expanded = false
                    },
                    scope = this,
                )
            }
        }
        if (customError) {
            Text(
                text = stringResource(R.string.dust_threshold_custom_error, DustPolicy.MAX_CUSTOM_DUST_SATS),
                style = TextStyle(fontSize = 12.sp),
                color = ErrorRed,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                textAlign = TextAlign.End,
            )
        }
    }
}

private val DUST_THRESHOLD_FIELD_WIDTH = 176.dp

/** Indent for a control nested under a settings row (icon 20dp + gap 8dp + 16dp). */
private val SUB_SETTING_START_INDENT = 44.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DustThresholdAnchor(
    customSelected: Boolean,
    currentMaxSats: Long,
    customDraft: String,
    customError: Boolean,
    customSaved: Boolean,
    expanded: Boolean,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit,
    scope: ExposedDropdownMenuBoxScope,
) {
    with(scope) {
        if (customSelected) {
            DustCustomField(
                value = customDraft,
                isError = customError,
                isSaved = customSaved,
                expanded = expanded,
                onValueChange = onDraftChange,
                onSave = onSave,
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
            )
        } else {
            CompactDropdownField(
                value = stringResource(R.string.dust_threshold_option_format, currentMaxSats),
                expanded = expanded,
                dense = true,
                modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DustThresholdMenu(
    expanded: Boolean,
    customSelected: Boolean,
    currentMaxSats: Long,
    onDismiss: () -> Unit,
    onPreset: (Long) -> Unit,
    onCustom: () -> Unit,
    scope: ExposedDropdownMenuBoxScope,
) {
    with(scope) {
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier =
                Modifier
                    .exposedDropdownSize(true)
                    .background(DarkSurface),
        ) {
            DustPolicy.MAX_DUST_OPTIONS_SATS.forEach { sats ->
                val selected = !customSelected && sats == currentMaxSats
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = stringResource(R.string.dust_threshold_option_format, sats),
                            subtitle = "",
                            selected = selected,
                        )
                    },
                    onClick = { onPreset(sats) },
                    leadingIcon = {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                            )
                        }
                    },
                )
            }
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = stringResource(R.string.loc_f22813ad),
                        subtitle = "",
                        selected = customSelected,
                    )
                },
                onClick = onCustom,
                leadingIcon = {
                    if (customSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = BitcoinOrange,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun DustCustomField(
    value: String,
    isError: Boolean,
    isSaved: Boolean,
    expanded: Boolean,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor =
        when {
            isError -> ErrorRed
            expanded -> BitcoinOrange
            else -> BorderColor
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .padding(start = IbisSpacing.Lg, end = IbisSpacing.Md, top = IbisSpacing.Sm, bottom = IbisSpacing.Sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle =
                TextStyle(
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                ),
            cursorBrush = SolidColor(BitcoinOrange),
            modifier = Modifier.weight(1f),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text =
                                stringResource(
                                    R.string.dust_threshold_custom_hint,
                                    DustPolicy.MAX_CUSTOM_DUST_SATS,
                                ),
                            style = TextStyle(fontSize = 14.sp),
                            color = TextSecondary.copy(alpha = 0.5f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    innerTextField()
                }
            },
        )
        Text(
            text =
                if (isSaved) {
                    stringResource(R.string.loc_3822fc21)
                } else {
                    stringResource(R.string.loc_f55495e0)
                },
            style = TextStyle(fontSize = 14.sp),
            color = if (isSaved) SuccessGreen else BitcoinOrange,
            modifier =
                Modifier
                    .clickable(onClick = onSave)
                    .padding(horizontal = 6.dp),
        )
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = null,
            tint = TextSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
}
private const val CUSTOM_DUST_MAX_DIGITS = 5

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeModeDropdown(
    currentMode: String,
    onModeSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val options = buildList {
        add(
            SwipeModeOption(
                id = SecureStorage.SWIPE_MODE_DISABLED,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_1ddabd37),
            ),
        )
        add(
            SwipeModeOption(
                id = SecureStorage.SWIPE_MODE_WALLETS,
                name = stringResource(R.string.loc_59c793f0),
                description = stringResource(R.string.loc_ff9f65eb),
            ),
        )
        add(
            SwipeModeOption(
                id = SecureStorage.SWIPE_MODE_SEND_RECEIVE,
                name = stringResource(R.string.loc_6ea25f47),
                description = stringResource(R.string.loc_6e8be5a6),
            ),
        )
        add(
            SwipeModeOption(
                id = SecureStorage.SWIPE_MODE_LAYERS,
                name = stringResource(R.string.loc_e124e866),
                description = stringResource(R.string.loc_62840d26),
            ),
        )
    }

    val selectedOption = options.find { it.id == currentMode } ?: options.first()

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        CompactDropdownField(
            value = selectedOption.name,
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
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = option.name,
                            subtitle = option.description,
                            selected = option.id == currentMode,
                        )
                    },
                    onClick = {
                        onModeSelected(option.id)
                        expanded = false
                    },
                    leadingIcon = {
                        if (option.id == currentMode) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                            )
                        }
                    },
                    twoLine = true,
                )
            }
        }
    }
}

/**
 * Data class for fee source options
 */
private data class FeeSourceOption(
    val id: String,
    val name: String,
    val description: String,
)

/**
 * Dropdown for selecting fee estimation source
 */
@Composable
private fun FeeSourceDropdown(
    currentSource: String,
    customUrl: String,
    torStatus: TorStatus,
    torBootstrapProgress: Int? = null,
    onSourceSelected: (String) -> Unit,
    onCustomSave: (String) -> Unit,
) {
    val context = LocalContext.current
    val isMempoolOnion = currentSource == SecureStorage.FEE_SOURCE_MEMPOOL_ONION
    val isMempool = currentSource == SecureStorage.FEE_SOURCE_MEMPOOL || isMempoolOnion
    val isRbitcoinOnion = currentSource == SecureStorage.FEE_SOURCE_RBITCOIN_ONION
    val isRbitcoin = currentSource == SecureStorage.FEE_SOURCE_RBITCOIN || isRbitcoinOnion
    val selectionKey =
        when {
            isMempool -> SecureStorage.FEE_SOURCE_MEMPOOL
            isRbitcoin -> SecureStorage.FEE_SOURCE_RBITCOIN
            else -> currentSource
        }
    val mempoolDescription = clearnetOrTorLabel()
    val rbitcoinDescription = clearnetOrTorLabel()
    val sourceOptions =
        listOf(
            FeeSourceOption(
                id = SecureStorage.FEE_SOURCE_OFF,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_ff1867f2),
            ),
            FeeSourceOption(
                id = SecureStorage.FEE_SOURCE_MEMPOOL,
                name = "mempool.space",
                description = mempoolDescription,
            ),
            FeeSourceOption(
                id = SecureStorage.FEE_SOURCE_RBITCOIN,
                name = "rbitcoin.space",
                description = rbitcoinDescription,
            ),
            FeeSourceOption(
                id = SecureStorage.FEE_SOURCE_ELECTRUM,
                name = stringResource(R.string.loc_aab4007b),
                description = stringResource(R.string.loc_aeca6ac4),
            ),
            FeeSourceOption(
                id = SecureStorage.FEE_SOURCE_CUSTOM,
                name = stringResource(R.string.loc_c032eff3),
                description = stringResource(R.string.loc_b3694f7f),
            ),
        )

    val selectedOption = sourceOptions.find { it.id == selectionKey } ?: sourceOptions.first()

    CustomUrlDropdownBox(
        isCustom = currentSource == SecureStorage.FEE_SOURCE_CUSTOM,
        closedLabel = selectedOption.name,
        customUrl = customUrl,
        torStatus = torStatus,
        torBootstrapProgress = torBootstrapProgress,
        fieldTrailingContent =
            if (isMempool || isRbitcoin) {
                {
                    InlineTorToggle(
                        checked = isMempoolOnion || isRbitcoinOnion,
                        onCheckedChange = { enabled ->
                            onSourceSelected(
                                when {
                                    isMempool ->
                                        if (enabled) {
                                            SecureStorage.FEE_SOURCE_MEMPOOL_ONION
                                        } else {
                                            SecureStorage.FEE_SOURCE_MEMPOOL
                                        }
                                    else ->
                                        if (enabled) {
                                            SecureStorage.FEE_SOURCE_RBITCOIN_ONION
                                        } else {
                                            SecureStorage.FEE_SOURCE_RBITCOIN
                                        }
                                },
                            )
                        },
                    )
                }
            } else {
                null
            },
        accent = BitcoinOrange,
        validate = { ServerUrlValidator.validate(it, context) },
        normalize = { ServerUrlValidator.normalize(it) },
        onSave = onCustomSave,
    ) { closeMenu ->
        sourceOptions.forEach { option ->
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = option.name,
                        subtitle = option.description,
                        selected = option.id == selectionKey,
                    )
                },
                onClick = {
                    onSourceSelected(
                        when {
                            option.id == SecureStorage.FEE_SOURCE_MEMPOOL && isMempoolOnion ->
                                SecureStorage.FEE_SOURCE_MEMPOOL_ONION
                            option.id == SecureStorage.FEE_SOURCE_RBITCOIN && isRbitcoinOnion ->
                                SecureStorage.FEE_SOURCE_RBITCOIN_ONION
                            else -> option.id
                        },
                    )
                    closeMenu()
                },
                leadingIcon = {
                    if (option.id == selectionKey) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = BitcoinOrange,
                        )
                    }
                },
                twoLine = true,
            )
        }
    }
}

/**
 * Subtitle for any dropdown option that the inline Tor toggle can move between clearnet and Tor.
 * Static on purpose - the toggle itself shows the active transport, so the option list only has to
 * say up front that both are available.
 */
@Composable
private fun clearnetOrTorLabel(): String = stringResource(R.string.settings_clearnet_or_tor)

@Composable
private fun InlineTorToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.loc_c89a3806),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.width(4.dp))
        SquareToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            trackWidth = 36.dp,
            trackHeight = 20.dp,
            thumbSize = 14.dp,
            thumbPadding = 3.dp,
            trackCornerRadius = 3.dp,
            thumbCornerRadius = 2.dp,
        )
    }
}

/**
 * Data class for price source options
 */
private data class PriceSourceOption(
    val id: String,
    val name: String,
    val description: String,
)

/**
 * Dropdown for selecting BTC/fiat price source
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PriceSourceDropdown(
    currentSource: String,
    onSourceSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val isMempoolOnion = currentSource == SecureStorage.PRICE_SOURCE_MEMPOOL_ONION
    val isMempool = currentSource == SecureStorage.PRICE_SOURCE_MEMPOOL || isMempoolOnion
    val selectionKey = if (isMempool) SecureStorage.PRICE_SOURCE_MEMPOOL else currentSource
    val mempoolDescription = clearnetOrTorLabel()
    val sourceOptions =
        listOf(
            PriceSourceOption(
                id = SecureStorage.PRICE_SOURCE_OFF,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_060e830f),
            ),
            PriceSourceOption(
                id = SecureStorage.PRICE_SOURCE_MEMPOOL,
                name = "mempool.space",
                description = mempoolDescription,
            ),
            PriceSourceOption(
                id = SecureStorage.PRICE_SOURCE_COINGECKO,
                name = "CoinGecko",
                description = stringResource(R.string.loc_bed05818),
            ),
            PriceSourceOption(
                id = SecureStorage.PRICE_SOURCE_YADIO,
                name = "Yadio.io",
                description = stringResource(R.string.loc_bed05818),
            ),
        )

    val selectedOption = sourceOptions.find { it.id == selectionKey } ?: sourceOptions.first()
    val historicalPricingTag = stringResource(R.string.price_source_historical_tag)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        CompactDropdownField(
            value = selectedOption.name,
            expanded = expanded,
            trailingContent =
                if (isMempool) {
                    {
                        InlineTorToggle(
                            checked = isMempoolOnion,
                            onCheckedChange = { enabled ->
                                onSourceSelected(
                                    if (enabled) {
                                        SecureStorage.PRICE_SOURCE_MEMPOOL_ONION
                                    } else {
                                        SecureStorage.PRICE_SOURCE_MEMPOOL
                                    },
                                )
                            },
                        )
                    }
                } else {
                    null
                },
            onChevronClick = { expanded = !expanded },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier =
                Modifier
                    .exposedDropdownSize(!isMempool)
                    .background(DarkSurface),
        ) {
            sourceOptions.forEach { option ->
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = option.name,
                            subtitle = option.description,
                            selected = option.id == selectionKey,
                            tag =
                                historicalPricingTag.takeIf {
                                    SecureStorage.supportsHistoricalTxFiatPricing(option.id)
                                },
                        )
                    },
                    onClick = {
                        onSourceSelected(
                            if (option.id == SecureStorage.PRICE_SOURCE_MEMPOOL && isMempoolOnion) {
                                SecureStorage.PRICE_SOURCE_MEMPOOL_ONION
                            } else {
                                option.id
                            },
                        )
                        expanded = false
                    },
                    leadingIcon = {
                        if (option.id == selectionKey) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                            )
                        }
                    },
                    twoLine = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PriceCurrencyDropdown(
    currentSource: String,
    currentCurrency: String,
    onCurrencySelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    val currencyOptions = remember(currentSource) { BtcPriceService.getSupportedFiatCurrencies(currentSource) }
    val selectedOption =
        currencyOptions.find { it.code == currentCurrency } ?: currencyOptions.firstOrNull()

    if (selectedOption == null) return

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        CompactDropdownField(
            value = "${selectedOption.code} · ${selectedOption.name}",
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
            currencyOptions.forEach { option ->
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = "${option.code} · ${option.name}",
                            subtitle = "",
                            selected = option.code == currentCurrency,
                        )
                    },
                    onClick = {
                        onCurrencySelected(option.code)
                        expanded = false
                    },
                    leadingIcon = {
                        if (option.code == currentCurrency) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                            )
                        }
                    },
                )
            }
        }
    }
}

private data class Layer2ApiSourceOption(
    val id: String,
    val name: String,
    val description: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SideSwapApiSourceDropdown(
    currentSource: String,
    onSourceSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val isTor = currentSource == SecureStorage.SIDESWAP_API_TOR
    val isSideSwap = currentSource == SecureStorage.SIDESWAP_API_CLEARNET || isTor
    val selectionKey = if (isSideSwap) SecureStorage.SIDESWAP_API_CLEARNET else currentSource
    val sideSwapDescription = clearnetOrTorLabel()
    val options =
        listOf(
            Layer2ApiSourceOption(
                id = SecureStorage.SIDESWAP_API_DISABLED,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_e4e0f733),
            ),
            Layer2ApiSourceOption(
                id = SecureStorage.SIDESWAP_API_CLEARNET,
                name = "SideSwap",
                description = sideSwapDescription,
            ),
        )
    val selectedOption = options.find { it.id == selectionKey } ?: options.first()

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        CompactDropdownField(
            value = selectedOption.name,
            expanded = expanded,
            trailingContent =
                if (isSideSwap) {
                    {
                        InlineTorToggle(
                            checked = isTor,
                            onCheckedChange = { enabled ->
                                onSourceSelected(
                                    if (enabled) {
                                        SecureStorage.SIDESWAP_API_TOR
                                    } else {
                                        SecureStorage.SIDESWAP_API_CLEARNET
                                    },
                                )
                            },
                        )
                    }
                } else {
                    null
                },
            onChevronClick = { expanded = !expanded },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.exposedDropdownSize(!isSideSwap).background(DarkSurface),
        ) {
            options.forEach { option ->
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = option.name,
                            subtitle = option.description,
                            selected = option.id == selectionKey,
                        )
                    },
                    onClick = {
                        onSourceSelected(
                            if (option.id == SecureStorage.SIDESWAP_API_CLEARNET && isTor) {
                                SecureStorage.SIDESWAP_API_TOR
                            } else {
                                option.id
                            },
                        )
                        expanded = false
                    },
                    leadingIcon = {
                        if (option.id == selectionKey) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                            )
                        }
                    },
                    twoLine = true,
                )
            }
        }
    }
}

private data class LiquidExplorerOption(
    val id: String,
    val name: String,
    val description: String,
)

private data class ArkExplorerOption(
    val id: String,
    val name: String,
    val description: String,
)

@Composable
private fun ArkEsploraDropdown(
    currentUrl: String,
    customUrl: String,
    aspUrl: String,
    torStatus: TorStatus,
    torBootstrapProgress: Int? = null,
    onPresetSelected: (String) -> Unit,
    onCustomSave: (String) -> Unit,
) {
    val matched = ArkEsploraPreset.match(currentUrl)
    val selected = ArkEsploraPreset.clearnetOf(matched)
    val onionVariant = ArkEsploraPreset.onionVariantOf(selected)
    val isOnionVariant = onionVariant != null && matched == onionVariant
    var customSelected by remember(currentUrl) {
        mutableStateOf(currentUrl.isNotBlank() && selected == null)
    }
    val invalidLabel = stringResource(R.string.ark_custom_esplora_invalid)
    val httpsRequiredLabel = stringResource(R.string.ark_custom_esplora_https_required)
    val onionSchemeLabel = stringResource(R.string.ark_custom_esplora_onion_scheme)
    val networkMismatchLabel = stringResource(R.string.ark_custom_esplora_network_mismatch)
    val selectedLabel =
        when {
            selected == null -> currentUrl
            else -> selected.label
        }

    CustomUrlDropdownBox(
        isCustom = customSelected,
        closedLabel = selectedLabel,
        customUrl =
            customUrl.ifBlank {
                currentUrl.takeIf { it.isNotBlank() && selected == null }.orEmpty()
            },
        torStatus = torStatus,
        torBootstrapProgress = torBootstrapProgress,
        fieldTrailingContent =
            if (onionVariant != null) {
                {
                    InlineTorToggle(
                        checked = isOnionVariant,
                        onCheckedChange = { enabled ->
                            onPresetSelected(
                                if (enabled) {
                                    onionVariant.url
                                } else {
                                    selected?.url.orEmpty()
                                },
                            )
                        },
                    )
                }
            } else {
                null
            },
        accent = ArkRust,
        validate = { raw ->
            arkEsploraValidationMessage(
                raw = raw,
                aspUrl = aspUrl,
                invalid = invalidLabel,
                httpsRequired = httpsRequiredLabel,
                onionScheme = onionSchemeLabel,
                networkMismatch = networkMismatchLabel,
            )
        },
        normalize = { ArkEndpointValidator.normalize(it) },
        onSave = onCustomSave,
    ) { closeMenu ->
        ArkEsploraPreset.entries
            .filterNot { it.isOnionVariant }
            .forEach { preset ->
                val isSelected = !customSelected && selected == preset
                val torVariant = ArkEsploraPreset.onionVariantOf(preset)
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = preset.label,
                            subtitle =
                                if (torVariant != null) {
                                    clearnetOrTorLabel()
                                } else {
                                    stringResource(R.string.loc_bed05818)
                                },
                            selected = isSelected,
                        )
                    },
                    onClick = {
                        customSelected = false
                        onPresetSelected(
                            if (torVariant != null && isOnionVariant) {
                                torVariant.url
                            } else {
                                preset.url
                            },
                        )
                        closeMenu()
                    },
                    leadingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = ArkRust,
                            )
                        }
                    },
                    twoLine = true,
                )
            }
        IbisDropdownMenuItem(
            text = {
                DropdownOptionText(
                    title = stringResource(R.string.loc_c032eff3),
                    subtitle = stringResource(R.string.loc_b3694f7f),
                    selected = customSelected,
                )
            },
            onClick = {
                customSelected = true
                closeMenu()
            },
            leadingIcon = {
                if (customSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.common_selected),
                        tint = ArkRust,
                    )
                }
            },
            twoLine = true,
        )
    }
}

/**
 * Self-contained dropdown whose anchor turns into a typing field (with Save and Tor status)
 * when [isCustom] is true. Only the arrow opens the menu in custom mode, so tapping the
 * field or Save never pops the menu. The caller supplies validation, normalisation, the
 * save callback and the menu items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomUrlDropdownBox(
    isCustom: Boolean,
    closedLabel: String,
    customUrl: String,
    torStatus: TorStatus,
    torBootstrapProgress: Int? = null,
    showTorStatus: Boolean = true,
    fieldTrailingContent: (@Composable () -> Unit)? = null,
    accent: androidx.compose.ui.graphics.Color,
    validate: (String) -> String?,
    normalize: (String) -> String,
    onSave: (String) -> Unit,
    menu: @Composable ColumnScope.(closeMenu: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var draft by remember(isCustom, customUrl) { mutableStateOf(customUrl) }
    var error by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(saved) {
        if (saved) {
            delay(3000.milliseconds)
            saved = false
        }
    }
    val isDraftOnion = settingsIsOnionUrl(draft)
    val torStatusText =
        when (torStatus) {
            TorStatus.CONNECTED -> stringResource(R.string.loc_892c0ce5)
            TorStatus.CONNECTING ->
                formatTorBootstrappingLabel(
                    stringResource(R.string.loc_1a2bbf31),
                    torBootstrapProgress,
                )
            TorStatus.STARTING ->
                formatTorBootstrappingLabel(
                    stringResource(R.string.loc_a4c47a71),
                    torBootstrapProgress,
                )
            TorStatus.ERROR -> stringResource(R.string.loc_27d8399b)
            TorStatus.DISCONNECTED, TorStatus.STOPPING -> stringResource(R.string.loc_d6353c61)
        }
    val torStatusColor =
        when (torStatus) {
            TorStatus.CONNECTED -> TorPurple
            TorStatus.CONNECTING, TorStatus.STARTING -> TorPurple.copy(alpha = 0.6f)
            TorStatus.ERROR -> ErrorRed
            TorStatus.DISCONNECTED, TorStatus.STOPPING -> TextSecondary
        }

    Column {
        ExposedDropdownMenuBox(
            expanded = expanded,
            // In custom mode the field is for typing/saving - only the arrow toggles the menu.
            onExpandedChange = { if (!isCustom) expanded = it },
        ) {
            if (isCustom) {
                CustomUrlAnchorField(
                    value = draft,
                    placeholder = stringResource(R.string.settings_custom_server_placeholder),
                    accent = accent,
                    isError = error != null,
                    isSaved = saved,
                    expanded = expanded,
                    onArrowClick = { expanded = !expanded },
                    onValueChange = {
                        draft = it
                        error = null
                        saved = false
                    },
                    onSave = {
                        val message = validate(draft)
                        if (message != null) {
                            error = message
                            saved = false
                        } else {
                            val normalizedUrl = normalize(draft)
                            error = null
                            draft = normalizedUrl
                            saved = true
                            onSave(normalizedUrl)
                        }
                    },
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
                )
            } else {
                CompactDropdownField(
                    value = closedLabel,
                    expanded = expanded,
                    trailingContent = fieldTrailingContent,
                    onChevronClick = { expanded = !expanded },
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                )
            }
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.exposedDropdownSize(fieldTrailingContent == null).background(DarkSurface),
            ) {
                menu { expanded = false }
            }
        }

        // Validation error and/or Tor status, directly under the field.
        val showTorStatusRow = showTorStatus && isDraftOnion
        if (isCustom && (error != null || showTorStatusRow)) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                if (showTorStatusRow) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier =
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(torStatusColor),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = torStatusText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = torStatusColor,
                        )
                    }
                }
            }
        }
    }
}

/** Editable dropdown anchor - URL text, Save label, and a roomy arrow that reopens the menu. */
@Composable
private fun CustomUrlAnchorField(
    value: String,
    placeholder: String,
    accent: androidx.compose.ui.graphics.Color,
    isError: Boolean,
    isSaved: Boolean,
    expanded: Boolean,
    onArrowClick: () -> Unit,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor =
        when {
            isError -> ErrorRed
            isSaved -> SuccessGreen
            expanded -> accent
            else -> BorderColor
        }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            textStyle =
                TextStyle(
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                ),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.weight(1f),
            decorationBox = { innerTextField ->
                // Same box height as the CompactDropdownField this replaces (40dp).
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TextStyle(fontSize = 13.sp),
                            color = TextSecondary.copy(alpha = 0.5f),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    innerTextField()
                }
            },
        )
        Text(
            text =
                if (isSaved) {
                    stringResource(R.string.loc_3822fc21)
                } else {
                    stringResource(R.string.loc_f55495e0)
                },
            style = TextStyle(fontSize = 13.sp),
            color = if (isSaved) SuccessGreen else accent,
            modifier =
                Modifier
                    .clickable(onClick = onSave)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
        )
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onArrowClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun LiquidExplorerDropdown(
    currentExplorer: String,
    customUrl: String,
    torStatus: TorStatus,
    torBootstrapProgress: Int? = null,
    onExplorerSelected: (String) -> Unit,
    onCustomSave: (String) -> Unit,
) {
    val context = LocalContext.current
    val isLiquidOnion = currentExplorer == SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK_ONION
    val isLiquidNetwork =
        currentExplorer == SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK || isLiquidOnion
    val selectionKey =
        if (isLiquidNetwork) SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK else currentExplorer
    val liquidDescription = clearnetOrTorLabel()
    val options =
        listOf(
            LiquidExplorerOption(
                id = SecureStorage.LIQUID_EXPLORER_DISABLED,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_bcc5378e),
            ),
            LiquidExplorerOption(
                id = SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK,
                name = "liquid.network",
                description = liquidDescription,
            ),
            LiquidExplorerOption(
                id = SecureStorage.LIQUID_EXPLORER_BLOCKSTREAM,
                name = "Blockstream",
                description = stringResource(R.string.loc_bed05818),
            ),
            LiquidExplorerOption(
                id = SecureStorage.LIQUID_EXPLORER_CUSTOM,
                name = stringResource(R.string.loc_c032eff3),
                description = stringResource(R.string.loc_b3694f7f),
            ),
        )
    val selectedOption = options.find { it.id == selectionKey } ?: options.first()

    CustomUrlDropdownBox(
        isCustom = currentExplorer == SecureStorage.LIQUID_EXPLORER_CUSTOM,
        closedLabel = selectedOption.name,
        customUrl = customUrl,
        torStatus = torStatus,
        torBootstrapProgress = torBootstrapProgress,
        showTorStatus = false,
        fieldTrailingContent =
            if (isLiquidNetwork) {
                {
                    InlineTorToggle(
                        checked = isLiquidOnion,
                        onCheckedChange = { enabled ->
                            onExplorerSelected(
                                if (enabled) {
                                    SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK_ONION
                                } else {
                                    SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK
                                },
                            )
                        },
                    )
                }
            } else {
                null
            },
        accent = BitcoinOrange,
        validate = { ServerUrlValidator.validate(it, context) },
        normalize = { ServerUrlValidator.normalize(it) },
        onSave = onCustomSave,
    ) { closeMenu ->
        options.forEach { option ->
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = option.name,
                        subtitle = option.description,
                        selected = option.id == selectionKey,
                    )
                },
                onClick = {
                    onExplorerSelected(
                        if (option.id == SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK && isLiquidOnion) {
                            SecureStorage.LIQUID_EXPLORER_LIQUID_NETWORK_ONION
                        } else {
                            option.id
                        },
                    )
                    closeMenu()
                },
                leadingIcon = {
                    if (option.id == selectionKey) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = BitcoinOrange,
                        )
                    }
                },
                twoLine = true,
            )
        }
    }
}

@Composable
private fun ArkExplorerDropdown(
    currentExplorer: String,
    customUrl: String,
    torStatus: TorStatus,
    torBootstrapProgress: Int? = null,
    onExplorerSelected: (String) -> Unit,
    onCustomSave: (String) -> Unit,
) {
    val context = LocalContext.current
    val isRbitcoinOnion = currentExplorer == SecureStorage.ARK_EXPLORER_RBITCOIN_ONION
    val isRbitcoin =
        currentExplorer == SecureStorage.ARK_EXPLORER_RBITCOIN || isRbitcoinOnion
    val selectionKey = if (isRbitcoin) SecureStorage.ARK_EXPLORER_RBITCOIN else currentExplorer
    val rbitcoinDescription = clearnetOrTorLabel()
    val options =
        listOf(
            ArkExplorerOption(
                id = SecureStorage.ARK_EXPLORER_DISABLED,
                name = stringResource(R.string.loc_7d880cb5),
                description = stringResource(R.string.loc_bcc5378e),
            ),
            ArkExplorerOption(
                id = SecureStorage.ARK_EXPLORER_RBITCOIN,
                name = stringResource(R.string.ark_explorer_name),
                description = rbitcoinDescription,
            ),
            ArkExplorerOption(
                id = SecureStorage.ARK_EXPLORER_CUSTOM,
                name = stringResource(R.string.loc_c032eff3),
                description = stringResource(R.string.loc_b3694f7f),
            ),
        )
    val selectedOption = options.find { it.id == selectionKey } ?: options.first()

    CustomUrlDropdownBox(
        isCustom = currentExplorer == SecureStorage.ARK_EXPLORER_CUSTOM,
        closedLabel = selectedOption.name,
        customUrl = customUrl,
        torStatus = torStatus,
        torBootstrapProgress = torBootstrapProgress,
        showTorStatus = false,
        fieldTrailingContent =
            if (isRbitcoin) {
                {
                    InlineTorToggle(
                        checked = isRbitcoinOnion,
                        onCheckedChange = { enabled ->
                            onExplorerSelected(
                                if (enabled) {
                                    SecureStorage.ARK_EXPLORER_RBITCOIN_ONION
                                } else {
                                    SecureStorage.ARK_EXPLORER_RBITCOIN
                                },
                            )
                        },
                    )
                }
            } else {
                null
            },
        accent = ArkRust,
        validate = { ServerUrlValidator.validate(it, context) },
        normalize = { ServerUrlValidator.normalize(it) },
        onSave = onCustomSave,
    ) { closeMenu ->
        options.forEach { option ->
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = option.name,
                        subtitle = option.description,
                        selected = option.id == selectionKey,
                    )
                },
                onClick = {
                    onExplorerSelected(
                        if (option.id == SecureStorage.ARK_EXPLORER_RBITCOIN && isRbitcoinOnion) {
                            SecureStorage.ARK_EXPLORER_RBITCOIN_ONION
                        } else {
                            option.id
                        },
                    )
                    closeMenu()
                },
                leadingIcon = {
                    if (option.id == selectionKey) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = ArkRust,
                        )
                    }
                },
                twoLine = true,
            )
        }
    }
}

/** Always-visible card used by the Layer 2 screen (no expand/collapse header). */
@Composable
private fun SettingsStaticCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(16.dp),
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                content()
            }
        }
    }
}

/** Owned by the app process, rather than a navigation entry that is destroyed on Back. */
internal class SettingsSectionSessionState {
    private val sections = mutableMapOf<String, MutableState<Boolean>>()

    fun expandedState(sectionId: String): MutableState<Boolean> =
        sections.getOrPut(sectionId) { mutableStateOf(false) }
}

private val settingsSectionSessionState = SettingsSectionSessionState()

@Composable
private fun SettingsSectionCard(
    sectionId: String,
    icon: ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by settingsSectionSessionState.expandedState(sectionId)
    val titleColor by
        animateColorAsState(
            targetValue = if (expanded) BitcoinOrange else MaterialTheme.colorScheme.onBackground,
            animationSpec = IbisMotion.quickSpec<Color>(),
            label = "settingsSectionTitleColor",
        )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = BitcoinOrange,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = titleColor,
                    )
                }
                Icon(
                    imageVector =
                        if (expanded) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                    contentDescription = null,
                    tint = TextSecondary,
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically(),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsLabeledControl(
    icon: ImageVector,
    label: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = BitcoinOrange,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(IbisSpacing.IconLabelGap))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        Spacer(modifier = Modifier.height(IbisFieldDefaults.LabelGap))
        // Indented to the label text so the control lines up under it instead of sitting at the
        // card edge (icon 20 + gap 8 = 28).
        Box(modifier = Modifier.padding(start = 28.dp)) {
            content()
        }
    }
}

@Composable
private fun ToggleOptionText(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground,
    subtitleColor: androidx.compose.ui.graphics.Color = TextSecondary,
    icon: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                icon()
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column {
            Text(
                text = title,
                style = TextStyle(fontSize = 15.sp),
                color = titleColor,
            )
            Text(
                text = subtitle,
                style = TextStyle(fontSize = 13.sp),
                color = subtitleColor,
            )
        }
    }
}

/**
 * Compact editable text field with a right-aligned Save button and optional error message.
 */
/**
 * Whether the URL points at an onion service.
 */
private fun settingsIsOnionUrl(url: String): Boolean =
    try {
        java.net.URI(url.trim()).host?.endsWith(".onion", ignoreCase = true) == true
    } catch (_: Exception) {
        url.contains(".onion", ignoreCase = true)
    }
