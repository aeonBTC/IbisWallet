package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPasteOff
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.data.model.SeedFormat
import github.aeonbtc.ibiswallet.data.model.StoredWallet
import github.aeonbtc.ibiswallet.data.model.WalletImportConfig
import github.aeonbtc.ibiswallet.data.model.WalletNetwork
import github.aeonbtc.ibiswallet.ui.components.Bip39SuggestionOverlay
import github.aeonbtc.ibiswallet.ui.components.CompactDropdownField
import github.aeonbtc.ibiswallet.ui.components.DropdownOptionText
import github.aeonbtc.ibiswallet.ui.components.ExpandableSectionHeader
import github.aeonbtc.ibiswallet.ui.components.FieldIconButton
import github.aeonbtc.ibiswallet.ui.components.IbisConfirmDialog
import github.aeonbtc.ibiswallet.ui.components.IbisDropdownMenuItem
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeDropdown
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeOption
import github.aeonbtc.ibiswallet.ui.components.SensitiveSeedIme
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.components.sensitiveSeedKeyboardOptions
import github.aeonbtc.ibiswallet.ui.localization.descriptionText
import github.aeonbtc.ibiswallet.ui.localization.seedVariantLabel
import github.aeonbtc.ibiswallet.ui.localization.selectorTitleText
import github.aeonbtc.ibiswallet.ui.theme.AccentTeal
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.BitcoinUtils
import github.aeonbtc.ibiswallet.util.Bip39ChecksumHelper
import github.aeonbtc.ibiswallet.util.ElectrumSeedUtil
import github.aeonbtc.ibiswallet.util.QrFormatParser
import github.aeonbtc.ibiswallet.util.SecureClipboard
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bitcoindevkit.Descriptor
import org.bitcoindevkit.DescriptorSecretKey
import org.bitcoindevkit.KeychainKind
import org.bitcoindevkit.Mnemonic
import org.bitcoindevkit.Network
import org.bitcoindevkit.NetworkKind
import org.bitcoindevkit.WordCount

private const val MIN_PIN_LENGTH = 4
private const val MAX_PIN_LENGTH = 12

private enum class DuressWordCountOption(val wordCount: WordCount) {
    TWELVE(WordCount.WORDS12),
    TWENTY_FOUR(WordCount.WORDS24),
}

@Composable
private fun DuressWordCountOption.labelText(): String =
    when (this) {
        DuressWordCountOption.TWELVE -> stringResource(R.string.loc_a34ad456)
        DuressWordCountOption.TWENTY_FOUR -> stringResource(R.string.loc_4e15e68f)
    }

private enum class DuressSeedSource {
    GENERATE,
    EXISTING,
}

@Composable
fun SecurityScreen(
    currentSecurityMethod: SecureStorage.SecurityMethod = SecureStorage.SecurityMethod.NONE,
    isPinCodeSet: Boolean = false,
    isBiometricLockEnabled: Boolean = false,
    currentLockTiming: SecureStorage.LockTiming = SecureStorage.LockTiming.WHEN_MINIMIZED,
    isBiometricAvailable: Boolean = false,
    screenshotsDisabled: Boolean = false,
    clearClipboardMode: SecureStorage.ClearClipboardMode =
        SecureStorage.ClearClipboardMode.DISABLED,
    randomizePinPad: Boolean = false,
    isSpendPinEnabled: Boolean = false,
    isBiometricSpendConfirmEnabled: Boolean = false,
    isDuressEnabled: Boolean = false,
    isDuressMode: Boolean = false,
    hasWallet: Boolean = true,
    autoWipeThreshold: SecureStorage.AutoWipeThreshold = SecureStorage.AutoWipeThreshold.DISABLED,
    isWipePinEnabled: Boolean = false,
    isCloakModeEnabled: Boolean = false,
    onSetPinCode: (String) -> Unit = {},
    onEnableBiometric: () -> Unit = {},
    onDisableBiometric: () -> Unit = {},
    onDisablePin: () -> Unit = {},
    onDisableSecurity: () -> Unit = {},
    onLockTimingChange: (SecureStorage.LockTiming) -> Unit = {},
    onScreenshotsDisabledChange: (Boolean) -> Unit = {},
    onClearClipboardModeChange: (SecureStorage.ClearClipboardMode) -> Unit = {},
    onRandomizePinPadChange: (Boolean) -> Unit = {},
    onSpendPinEnabledChange: (Boolean) -> Unit = {},
    onBiometricSpendConfirmChange: (Boolean) -> Unit = {},
    onSetupDuress: (
        pin: String,
        config: WalletImportConfig,
    ) -> Unit = { _, _ -> },
    onDisableDuress: () -> Unit = {},
    onAutoWipeThresholdChange: (SecureStorage.AutoWipeThreshold) -> Unit = {},
    onSetupWipePin: (String) -> Unit = {},
    onDisableWipePin: () -> Unit = {},
    onEnableCloakMode: (code: String) -> Unit = {},
    onDisableCloakMode: () -> Unit = {},
    onRestartApp: () -> Unit = {},
    onPinSetupActiveChange: (Boolean) -> Unit = {},
    onBack: () -> Unit = {},
) {
    var showPinSetup by remember { mutableStateOf(false) }
    var showDuressSetup by remember { mutableStateOf(false) }
    var showWipePinSetup by remember { mutableStateOf(false) }
    var showCloakSetup by remember { mutableStateOf(false) }

    // Notify parent when any PIN setup sub-screen is active
    val isPinSetupActive = showPinSetup || showDuressSetup || showWipePinSetup || showCloakSetup
    LaunchedEffect(isPinSetupActive) {
        onPinSetupActiveChange(isPinSetupActive)
    }
    var showDisableConfirmDialog by remember { mutableStateOf(false) }
    var showDisableBiometricDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }
    var showDisableDuressDialog by remember { mutableStateOf(false) }
    var showAutoWipeConfirmDialog by remember { mutableStateOf(false) }
    var showWipePinConfirmDialog by remember { mutableStateOf(false) }
    var showDisableWipePinDialog by remember { mutableStateOf(false) }
    var showDisableCloakDialog by remember { mutableStateOf(false) }
    var showCloakRestartDialog by remember { mutableStateOf(false) }

    if (showCloakSetup) {
        CloakCodeSetupScreen(
            onCodeSet = { code ->
                onEnableCloakMode(code)
                showCloakSetup = false
                showCloakRestartDialog = true
            },
            onBack = { showCloakSetup = false },
        )
    } else if (showDuressSetup) {
        DuressSetupScreen(
            currentSecurityMethod = currentSecurityMethod,
            onDuressSet = { pin, config ->
                onSetupDuress(pin, config)
                showDuressSetup = false
            },
            onBack = { showDuressSetup = false },
        )
    } else if (showWipePinSetup) {
        WipePinSetupScreen(
            currentSecurityMethod = currentSecurityMethod,
            onWipePinSet = { pin ->
                onSetupWipePin(pin)
                showWipePinSetup = false
            },
            onBack = { showWipePinSetup = false },
        )
    } else if (showPinSetup) {
        PinSetupScreen(
            onPinSet = { pin ->
                onSetPinCode(pin)
                showPinSetup = false
            },
            onBack = {
                showPinSetup = false
            },
        )
    } else {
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
                    text = stringResource(R.string.loc_3cedb797),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            val isBiometricEnabled = isBiometricLockEnabled
            val isPinEnabled = isPinCodeSet
            val isSecurityActive = isPinCodeSet || isBiometricLockEnabled
            val canEnableDuress = isSecurityActive && hasWallet
            val showDuressEnabled = isDuressEnabled && !isDuressMode
            val isAutoWipeSecurityActive = isSecurityActive
            // The Wipe PIN is entered on the lock-screen PIN pad, so it is only
            // offered when a PIN code exists. An already-configured wipe PIN
            // stays toggleable so removing the PIN can still turn it off.
            val isWipePinSupported = isPinEnabled
            val canToggleWipePin = isAutoWipeSecurityActive && (isWipePinSupported || isWipePinEnabled)

            // General privacy
            SecuritySectionCard(title = stringResource(R.string.loc_01940fd6)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onScreenshotsDisabledChange(!screenshotsDisabled) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = null,
                            tint = BitcoinOrange,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.loc_714c3012),
                            subtitle = stringResource(R.string.loc_0d6a729c),
                        )
                    }

                    SquareToggle(
                        checked = screenshotsDisabled,
                        onCheckedChange = onScreenshotsDisabledChange,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                val clearClipboardEnabled =
                    clearClipboardMode != SecureStorage.ClearClipboardMode.DISABLED
                val clearClipboardSubtitle =
                    if (clearClipboardEnabled) {
                        clearClipboardModeLabel(clearClipboardMode)
                    } else {
                        stringResource(R.string.security_clear_clipboard_subtitle_off)
                    }
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onClearClipboardModeChange(
                                    if (clearClipboardEnabled) {
                                        SecureStorage.ClearClipboardMode.DISABLED
                                    } else {
                                        SecureStorage.ClearClipboardMode.ON_APP_CLOSE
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
                            imageVector = Icons.Default.ContentPasteOff,
                            contentDescription = null,
                            tint = BitcoinOrange,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.security_clear_clipboard_title),
                            subtitle = clearClipboardSubtitle,
                        )
                    }

                    SquareToggle(
                        checked = clearClipboardEnabled,
                        onCheckedChange = { enabled ->
                            onClearClipboardModeChange(
                                if (enabled) {
                                    SecureStorage.ClearClipboardMode.ON_APP_CLOSE
                                } else {
                                    SecureStorage.ClearClipboardMode.DISABLED
                                },
                            )
                        },
                    )
                }

                if (clearClipboardEnabled) {
                    ClearClipboardModeDropdown(
                        currentMode = clearClipboardMode,
                        onModeSelected = onClearClipboardModeChange,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp, top = 12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // App lock is hidden in duress mode - disabling it from a decoy session
            // would migrate every wallet under the duress master and brick the
            // real wallet. SecureStorage refuses it as a backstop.
            if (!isDuressMode) {
            SecuritySectionCard(title = stringResource(R.string.loc_a06704d8)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = isBiometricAvailable || isBiometricEnabled) {
                                if (!isBiometricEnabled) {
                                    onEnableBiometric()
                                } else if (isPinEnabled) {
                                    showDisableBiometricDialog = true
                                } else {
                                    showDisableConfirmDialog = true
                                }
                            },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = if (isBiometricAvailable) BitcoinOrange else TextSecondary.copy(alpha = 0.5f),
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.loc_922337f3),
                            subtitle =
                                if (isBiometricAvailable) {
                                    stringResource(R.string.loc_b2481aa2)
                                } else {
                                    stringResource(R.string.loc_3e2ca137)
                                },
                            titleColor =
                                if (isBiometricAvailable) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    TextSecondary.copy(alpha = 0.5f)
                                },
                            subtitleColor =
                                if (isBiometricAvailable) {
                                    TextSecondary
                                } else {
                                    TextSecondary.copy(alpha = 0.5f)
                                },
                        )
                    }

                    SquareToggle(
                        checked = isBiometricEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                onEnableBiometric()
                            } else if (isPinEnabled) {
                                showDisableBiometricDialog = true
                            } else {
                                showDisableConfirmDialog = true
                            }
                        },
                        enabled = isBiometricAvailable || isBiometricEnabled,
                    )
                }

                // Spend confirmation hangs directly under biometric
                if (isBiometricEnabled) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp, top = 12.dp),
                    ) {
                        val canToggleBiometricSpendConfirm =
                            isBiometricAvailable || isBiometricSpendConfirmEnabled
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .then(
                                        if (canToggleBiometricSpendConfirm) {
                                            Modifier.clickable {
                                                onBiometricSpendConfirmChange(!isBiometricSpendConfirmEnabled)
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
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint =
                                        if (canToggleBiometricSpendConfirm) {
                                            BitcoinOrange
                                        } else {
                                            TextSecondary.copy(alpha = 0.5f)
                                        },
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                ToggleOptionText(
                                    title = stringResource(R.string.security_biometric_spend_confirm_title),
                                    subtitle = stringResource(R.string.security_biometric_spend_confirm_subtitle),
                                    titleColor =
                                        if (canToggleBiometricSpendConfirm) {
                                            MaterialTheme.colorScheme.onBackground
                                        } else {
                                            TextSecondary.copy(alpha = 0.5f)
                                        },
                                    subtitleColor =
                                        if (canToggleBiometricSpendConfirm) {
                                            TextSecondary
                                        } else {
                                            TextSecondary.copy(alpha = 0.5f)
                                        },
                                )
                            }

                            SquareToggle(
                                checked = isBiometricSpendConfirmEnabled,
                                onCheckedChange = onBiometricSpendConfirmChange,
                                enabled = canToggleBiometricSpendConfirm,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (!isPinEnabled) {
                                    showPinSetup = true
                                } else if (isBiometricEnabled) {
                                    showDisablePinDialog = true
                                } else {
                                    showDisableConfirmDialog = true
                                }
                            },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = BitcoinOrange,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.loc_4355b799),
                            subtitle =
                                stringResource(
                                    R.string.security_pin_unlock_code_format,
                                    MIN_PIN_LENGTH,
                                    MAX_PIN_LENGTH,
                                ),
                        )
                    }

                    SquareToggle(
                        checked = isPinEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showPinSetup = true
                            } else if (isBiometricEnabled) {
                                showDisablePinDialog = true
                            } else {
                                showDisableConfirmDialog = true
                            }
                        },
                    )
                }

                // Spend PIN and pad options hang directly under PIN
                if (isPinEnabled) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 32.dp, top = 12.dp),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSpendPinEnabledChange(!isSpendPinEnabled) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Password,
                                    contentDescription = null,
                                    tint = BitcoinOrange,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                ToggleOptionText(
                                    title = stringResource(R.string.security_spend_pin_title),
                                    subtitle = stringResource(R.string.security_spend_pin_subtitle),
                                )
                            }

                            SquareToggle(
                                checked = isSpendPinEnabled,
                                onCheckedChange = onSpendPinEnabledChange,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onRandomizePinPadChange(!randomizePinPad) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = BitcoinOrange,
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                ToggleOptionText(
                                    title = stringResource(R.string.loc_6e64c96f),
                                    subtitle = stringResource(R.string.security_randomize_pin_subtitle),
                                )
                            }

                            SquareToggle(
                                checked = randomizePinPad,
                                onCheckedChange = onRandomizePinPadChange,
                            )
                        }
                    }
                }

                // Lock Timer applies to both methods, so it sits under both toggles
                if (isSecurityActive) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.loc_599c7d5f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    LockTimingDropdown(
                        currentTiming = currentLockTiming,
                        onTimingSelected = onLockTimingChange,
                    )
                }
            }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Auto-Wipe
            SecuritySectionCard(
                title = stringResource(R.string.loc_10bf1589),
                titleColor = if (isAutoWipeSecurityActive) BitcoinOrange else BitcoinOrange.copy(alpha = 0.4f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint =
                                if (isAutoWipeSecurityActive && autoWipeThreshold != SecureStorage.AutoWipeThreshold.DISABLED) {
                                    ErrorRed
                                } else if (isAutoWipeSecurityActive) {
                                    BitcoinOrange
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.loc_4e19a59a),
                            subtitle =
                                if (isAutoWipeSecurityActive) {
                                    stringResource(R.string.loc_3bbee4d1)
                                } else {
                                    stringResource(R.string.loc_560ec39d)
                                },
                            titleColor =
                                if (isAutoWipeSecurityActive) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                            subtitleColor =
                                if (isAutoWipeSecurityActive) {
                                    TextSecondary
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                        )
                    }

                    SquareToggle(
                        checked = autoWipeThreshold != SecureStorage.AutoWipeThreshold.DISABLED,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showAutoWipeConfirmDialog = true
                            } else {
                                onAutoWipeThresholdChange(SecureStorage.AutoWipeThreshold.DISABLED)
                            }
                        },
                        enabled = isAutoWipeSecurityActive,
                    )
                }

                if (autoWipeThreshold != SecureStorage.AutoWipeThreshold.DISABLED) {
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SecureStorage.AutoWipeThreshold.entries
                            .filter { it != SecureStorage.AutoWipeThreshold.DISABLED }
                            .forEach { threshold ->
                                val isSelected = threshold == autoWipeThreshold
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (isSelected) {
                                                    ErrorRed.copy(alpha = 0.15f)
                                                } else {
                                                    Color.Transparent
                                                },
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (isSelected) ErrorRed else BorderColor,
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            .clickable { onAutoWipeThresholdChange(threshold) }
                                            .padding(vertical = 8.dp),
                                ) {
                                    Text(
                                        text = "${threshold.attempts}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) ErrorRed else TextSecondary,
                                    )
                                }
                            }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (canToggleWipePin) {
                                    Modifier.clickable {
                                        if (!isWipePinEnabled) {
                                            if (isWipePinSupported) showWipePinConfirmDialog = true
                                        } else {
                                            showDisableWipePinDialog = true
                                        }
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
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint =
                                if (canToggleWipePin && isWipePinEnabled) {
                                    ErrorRed
                                } else if (canToggleWipePin) {
                                    BitcoinOrange
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.security_wipe_pin_title),
                            subtitle =
                                when {
                                    !isWipePinSupported ->
                                        stringResource(R.string.security_wipe_pin_requires_pin)
                                    !isAutoWipeSecurityActive ->
                                        stringResource(R.string.loc_560ec39d)
                                    isCloakModeEnabled ->
                                        stringResource(R.string.security_wipe_pin_subtitle_with_cloak)
                                    else ->
                                        stringResource(R.string.security_wipe_pin_subtitle)
                                },
                            titleColor =
                                if (canToggleWipePin) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                            subtitleColor =
                                if (canToggleWipePin) {
                                    TextSecondary
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                        )
                    }

                    SquareToggle(
                        checked = isWipePinEnabled,
                        onCheckedChange = { enabled ->
                            if (!enabled) {
                                showDisableWipePinDialog = true
                            } else if (isWipePinSupported) {
                                showWipePinConfirmDialog = true
                            }
                        },
                        enabled = canToggleWipePin,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Duress Wallet - keep layout identical in duress so decoy mode is not telegraphed
            SecuritySectionCard(
                title = stringResource(R.string.security_duress_section_title),
                titleColor = if (canEnableDuress) BitcoinOrange else BitcoinOrange.copy(alpha = 0.4f),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .then(
                                if (canEnableDuress) {
                                    Modifier.clickable {
                                        if (!showDuressEnabled) {
                                            showDuressSetup = true
                                        } else {
                                            showDisableDuressDialog = true
                                        }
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
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (canEnableDuress) BitcoinOrange else TextSecondary.copy(alpha = 0.4f),
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.loc_b68140bc),
                            subtitle =
                                if (!isSecurityActive) {
                                    stringResource(R.string.loc_a1d57483)
                                } else if (!hasWallet) {
                                    stringResource(R.string.loc_96e7526f)
                                } else {
                                    stringResource(R.string.loc_f6649c50)
                                },
                            titleColor =
                                if (canEnableDuress) {
                                    MaterialTheme.colorScheme.onBackground
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                            subtitleColor =
                                if (canEnableDuress) {
                                    TextSecondary
                                } else {
                                    TextSecondary.copy(alpha = 0.4f)
                                },
                        )
                    }

                    SquareToggle(
                        checked = showDuressEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showDuressSetup = true
                            } else {
                                showDisableDuressDialog = true
                            }
                        },
                        enabled = canEnableDuress,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Cloak Mode
            SecuritySectionCard(title = stringResource(R.string.loc_bd14b437)) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (!isCloakModeEnabled) {
                                    showCloakSetup = true
                                } else {
                                    showDisableCloakDialog = true
                                }
                            },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Visibility,
                            contentDescription = null,
                            tint = BitcoinOrange,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ToggleOptionText(
                            title = stringResource(R.string.loc_127261f8),
                            subtitle =
                                if (isCloakModeEnabled) {
                                    if (isWipePinEnabled) {
                                        stringResource(R.string.security_cloak_enabled_with_wipe_subtitle)
                                    } else {
                                        stringResource(R.string.loc_72808e02)
                                    }
                                } else {
                                    stringResource(R.string.loc_5d688c9a)
                                },
                        )
                    }

                    SquareToggle(
                        checked = isCloakModeEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) {
                                showCloakSetup = true
                            } else {
                                showDisableCloakDialog = true
                            }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Disable Cloak Mode Confirmation Dialog
        if (showDisableCloakDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showDisableCloakDialog = false },
                title = stringResource(R.string.loc_3139ebdd),
                message = stringResource(R.string.loc_aa09917b),
                confirmText = stringResource(R.string.loc_80f874cd),
                confirmColor = ErrorRed,
                onConfirm = {
                    onDisableCloakMode()
                    showDisableCloakDialog = false
                    onRestartApp()
                },
            )
        }

        // Cloak Mode Restart Prompt
        if (showCloakRestartDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showCloakRestartDialog = false },
                title = stringResource(R.string.loc_2a9da994),
                message = stringResource(R.string.security_cloak_restart_message),
                confirmText = stringResource(R.string.loc_28441b9b),
                onConfirm = {
                    showCloakRestartDialog = false
                    onRestartApp()
                },
                dismissText = stringResource(R.string.loc_2dc29d4d),
            )
        }

        // Disable Duress Confirmation Dialog
        if (showDisableDuressDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showDisableDuressDialog = false },
                title = stringResource(R.string.loc_4b582481),
                message = stringResource(R.string.loc_cd305fb8),
                confirmText = stringResource(R.string.loc_80f874cd),
                confirmColor = ErrorRed,
                onConfirm = {
                    onDisableDuress()
                    showDisableDuressDialog = false
                },
            )
        }

        // Enable Auto-Wipe Confirmation Dialog
        if (showAutoWipeConfirmDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showAutoWipeConfirmDialog = false },
                title = stringResource(R.string.loc_5e0c0f5b),
                confirmText = stringResource(R.string.loc_f40ccd04),
                confirmColor = ErrorRed,
                onConfirm = {
                    onAutoWipeThresholdChange(SecureStorage.AutoWipeThreshold.AFTER_10)
                    showAutoWipeConfirmDialog = false
                },
                body = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.loc_f7b9c073),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = stringResource(R.string.loc_5ed5bb5d),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed,
                        )
                    }
                },
            )
        }

        // Enable Wipe PIN Confirmation Dialog
        if (showWipePinConfirmDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showWipePinConfirmDialog = false },
                title = stringResource(R.string.security_wipe_pin_enable_title),
                confirmText = stringResource(R.string.loc_f40ccd04),
                confirmColor = ErrorRed,
                onConfirm = {
                    showWipePinConfirmDialog = false
                    showWipePinSetup = true
                },
                body = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.security_wipe_pin_enable_message),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = stringResource(R.string.loc_5ed5bb5d),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed,
                        )
                    }
                },
            )
        }

        // Disable Wipe PIN Confirmation Dialog
        if (showDisableWipePinDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showDisableWipePinDialog = false },
                title = stringResource(R.string.security_wipe_pin_disable_title),
                message = stringResource(R.string.security_wipe_pin_disable_message),
                confirmText = stringResource(R.string.loc_80f874cd),
                confirmColor = ErrorRed,
                onConfirm = {
                    onDisableWipePin()
                    showDisableWipePinDialog = false
                },
            )
        }

        // Disable Biometric Confirmation Dialog
        if (showDisableBiometricDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showDisableBiometricDialog = false },
                title = stringResource(R.string.security_disable_biometric_title),
                message = stringResource(R.string.security_disable_biometric_message),
                confirmText = stringResource(R.string.loc_80f874cd),
                confirmColor = ErrorRed,
                onConfirm = {
                    onDisableBiometric()
                    showDisableBiometricDialog = false
                },
            )
        }

        // Disable PIN Confirmation Dialog
        if (showDisablePinDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showDisablePinDialog = false },
                title = stringResource(R.string.security_disable_pin_title),
                message = stringResource(R.string.security_disable_pin_message),
                confirmText = stringResource(R.string.loc_80f874cd),
                confirmColor = ErrorRed,
                onConfirm = {
                    onDisablePin()
                    showDisablePinDialog = false
                },
            )
        }

        // Disable Security Confirmation Dialog
        if (showDisableConfirmDialog) {
            IbisConfirmDialog(
                onDismissRequest = { showDisableConfirmDialog = false },
                title = stringResource(R.string.loc_c47ba42d),
                message = stringResource(R.string.loc_38a084fc),
                confirmText = stringResource(R.string.loc_80f874cd),
                confirmColor = ErrorRed,
                onConfirm = {
                    onDisableSecurity()
                    showDisableConfirmDialog = false
                },
            )
        }
    }
}

@Composable
private fun PinSetupScreen(
    onPinSet: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val secureStorage = remember { SecureStorage.getInstance(context) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) } // 1 = enter PIN, 2 = confirm PIN
    var error by remember { mutableStateOf<String?>(null) }
    val pinsDontMatch = stringResource(R.string.security_wipe_pin_mismatch)
    val mustDifferDuress = stringResource(R.string.security_wipe_pin_must_differ_duress)
    val mustDifferWipe = stringResource(R.string.security_wipe_pin_must_differ_wipe)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(IbisSpacing.ScreenGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header with back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (step == 2) {
                        step = 1
                        confirmPin = ""
                        error = null
                    } else {
                        onBack()
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.loc_cdfc6e09),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Title
            Text(
                text =
                    if (step == 1) {
                        stringResource(R.string.loc_40a878b7)
                    } else {
                        stringResource(R.string.loc_c3d36da0)
                    },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text =
                    when {
                        step == 1 ->
                            stringResource(
                                R.string.security_enter_pin_range_format,
                                MIN_PIN_LENGTH,
                                MAX_PIN_LENGTH,
                            )
                        else -> stringResource(R.string.loc_c3c70203)
                    },
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // PIN dots indicator - only show entered digits
            val currentPin = if (step == 1) pin else confirmPin
            if (currentPin.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(currentPin.length) {
                        Box(
                            modifier =
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(BitcoinOrange),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Error message
            Box(
                modifier = Modifier.heightIn(min = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Number pad
            PinNumberPad(
                onNumberClick = { number ->
                    val maxLen = if (step == 2) pin.length else MAX_PIN_LENGTH
                    val currentPin = if (step == 1) pin else confirmPin
                    if (currentPin.length < maxLen) {
                        if (step == 1) {
                            pin += number
                            error = null
                        } else {
                            confirmPin += number
                            error = null
                        }
                    }
                },
                onBackspaceClick = {
                    if (step == 1 && pin.isNotEmpty()) {
                        pin = pin.dropLast(1)
                        error = null
                    } else if (step == 2 && confirmPin.isNotEmpty()) {
                        confirmPin = confirmPin.dropLast(1)
                        error = null
                    }
                },
                onConfirmClick =
                    when (step) {
                        1 ->
                            if (pin.length >= MIN_PIN_LENGTH) {
                                {
                                    when {
                                        secureStorage.isDuressEnabled() &&
                                            secureStorage.pinMatchesDuress(pin) -> {
                                            error = mustDifferDuress
                                            pin = ""
                                        }
                                        secureStorage.pinMatchesWipe(pin) -> {
                                            error = mustDifferWipe
                                            pin = ""
                                        }
                                        else -> {
                                            step = 2
                                            error = null
                                        }
                                    }
                                }
                            } else {
                                null
                            }
                        2 ->
                            if (confirmPin.length == pin.length) {
                                {
                                    if (pin == confirmPin) {
                                        onPinSet(pin)
                                    } else {
                                        error = pinsDontMatch
                                        confirmPin = ""
                                    }
                                }
                            } else {
                                null
                            }
                        else -> null
                    },
                confirmLabel = if (step == 1) "Next" else "Confirm",
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WipePinSetupScreen(
    currentSecurityMethod: SecureStorage.SecurityMethod,
    onWipePinSet: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val secureStorage = remember { SecureStorage.getInstance(context) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }
    val pinsDontMatch = stringResource(R.string.security_wipe_pin_mismatch)
    val mustDifferUnlock = stringResource(R.string.security_wipe_pin_must_differ_unlock)
    val mustDifferDuress = stringResource(R.string.security_wipe_pin_must_differ_duress)
    val mustDifferCloak = stringResource(R.string.security_wipe_pin_must_differ_cloak)
    val isCloakEnabled = secureStorage.isCloakModeEnabled()

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(IbisSpacing.ScreenGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (step == 2) {
                        step = 1
                        confirmPin = ""
                        error = null
                    } else {
                        onBack()
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.loc_cdfc6e09),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text =
                    if (step == 1) {
                        stringResource(R.string.security_wipe_pin_create_title)
                    } else {
                        stringResource(R.string.security_wipe_pin_confirm_title)
                    },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text =
                    when {
                        step == 1 ->
                            stringResource(
                                R.string.security_enter_pin_range_format,
                                MIN_PIN_LENGTH,
                                MAX_PIN_LENGTH,
                            )
                        else -> stringResource(R.string.loc_c3c70203)
                    },
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
            )

            if (isCloakEnabled) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.security_wipe_pin_cloak_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            val currentPin = if (step == 1) pin else confirmPin
            if (currentPin.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(currentPin.length) {
                        Box(
                            modifier =
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(ErrorRed),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            Box(
                modifier = Modifier.heightIn(min = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            PinNumberPad(
                onNumberClick = { number ->
                    val maxLen = if (step == 2) pin.length else MAX_PIN_LENGTH
                    val activePin = if (step == 1) pin else confirmPin
                    if (activePin.length < maxLen) {
                        if (step == 1) {
                            pin += number
                            error = null
                        } else {
                            confirmPin += number
                            error = null
                        }
                    }
                },
                onBackspaceClick = {
                    if (step == 1 && pin.isNotEmpty()) {
                        pin = pin.dropLast(1)
                        error = null
                    } else if (step == 2 && confirmPin.isNotEmpty()) {
                        confirmPin = confirmPin.dropLast(1)
                        error = null
                    }
                },
                onConfirmClick =
                    when (step) {
                        1 ->
                            if (pin.length >= MIN_PIN_LENGTH) {
                                {
                                    when {
                                        // The PIN hash survives switching to biometric
                                        // (it is the fallback), so check existence, not method.
                                        secureStorage.hasPinCode() &&
                                            secureStorage.pinMatchesCurrent(pin) -> {
                                            error = mustDifferUnlock
                                            pin = ""
                                        }
                                        secureStorage.isDuressEnabled() &&
                                            secureStorage.pinMatchesDuress(pin) -> {
                                            error = mustDifferDuress
                                            pin = ""
                                        }
                                        secureStorage.codeMatchesCloak(pin) -> {
                                            error = mustDifferCloak
                                            pin = ""
                                        }
                                        else -> {
                                            step = 2
                                            error = null
                                        }
                                    }
                                }
                            } else {
                                null
                            }
                        2 ->
                            if (confirmPin.length == pin.length) {
                                {
                                    if (pin == confirmPin) {
                                        onWipePinSet(pin)
                                    } else {
                                        error = pinsDontMatch
                                        confirmPin = ""
                                    }
                                }
                            } else {
                                null
                            }
                        else -> null
                    },
                confirmLabel = if (step == 1) "Next" else "Confirm",
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PinNumberPad(
    onNumberClick: (String) -> Unit,
    onBackspaceClick: () -> Unit,
    onConfirmClick: (() -> Unit)? = null,
    confirmLabel: String = "Confirm",
) {
    val numbers =
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", ""),
        )

    val keypadButtonSize = 72.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        numbers.forEachIndexed { rowIndex, row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEachIndexed { colIndex, number ->
                    when {
                        // Empty space in bottom-left
                        rowIndex == 3 && colIndex == 0 -> {
                            Spacer(modifier = Modifier.size(keypadButtonSize))
                        }
                        // Backspace button in bottom-right
                        rowIndex == 3 && colIndex == 2 -> {
                            IconButton(
                                onClick = onBackspaceClick,
                                modifier =
                                    Modifier
                                        .size(keypadButtonSize)
                                        .clip(CircleShape)
                                        .background(DarkCard),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = stringResource(R.string.loc_3d1100cc),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        // Number buttons
                        number.isNotEmpty() -> {
                            Button(
                                onClick = { onNumberClick(number) },
                                modifier = Modifier.size(keypadButtonSize),
                                shape = CircleShape,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = DarkCard,
                                        contentColor = MaterialTheme.colorScheme.onBackground,
                                    ),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text(
                                    text = number,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontSize = 28.sp,
                                )
                            }
                        }
                        // Empty space
                        else -> {
                            Spacer(modifier = Modifier.size(keypadButtonSize))
                        }
                    }
                }
            }
        }

        // Confirm button row below the number pad
        Spacer(modifier = Modifier.height(8.dp))

        IbisPrimaryButton(
            onClick = { onConfirmClick?.invoke() },
            enabled = onConfirmClick != null,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 240.dp)
                    .heightIn(min = 48.dp),
            accentColor = BitcoinOrange,
        ) {
            Text(
                text = confirmLabel,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun lockTimingLabel(timing: SecureStorage.LockTiming): String =
    when (timing) {
        SecureStorage.LockTiming.DISABLED -> stringResource(R.string.loc_7d880cb5)
        SecureStorage.LockTiming.WHEN_MINIMIZED -> stringResource(R.string.security_lock_timing_when_minimized)
        SecureStorage.LockTiming.ON_SCREEN_OFF -> stringResource(R.string.security_lock_timing_on_screen_off)
        SecureStorage.LockTiming.AFTER_1_MIN -> stringResource(R.string.security_lock_timing_after_1_min)
        SecureStorage.LockTiming.AFTER_5_MIN -> stringResource(R.string.security_lock_timing_after_5_min)
    }

@Composable
private fun clearClipboardModeLabel(mode: SecureStorage.ClearClipboardMode): String =
    when (mode) {
        SecureStorage.ClearClipboardMode.DISABLED ->
            stringResource(R.string.loc_7d880cb5)
        SecureStorage.ClearClipboardMode.ON_LOCK ->
            stringResource(R.string.security_clear_clipboard_when_on_lock)
        SecureStorage.ClearClipboardMode.ON_APP_CLOSE ->
            stringResource(R.string.security_clear_clipboard_when_on_app_close)
        SecureStorage.ClearClipboardMode.ON_LOCK_AND_CLOSE ->
            stringResource(R.string.security_clear_clipboard_when_on_lock_and_close)
        SecureStorage.ClearClipboardMode.WHEN_MINIMIZED ->
            stringResource(R.string.security_clear_clipboard_when_minimized)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClearClipboardModeDropdown(
    currentMode: SecureStorage.ClearClipboardMode,
    onModeSelected: (SecureStorage.ClearClipboardMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val options =
        listOf(
            SecureStorage.ClearClipboardMode.ON_LOCK,
            SecureStorage.ClearClipboardMode.ON_APP_CLOSE,
            SecureStorage.ClearClipboardMode.ON_LOCK_AND_CLOSE,
            SecureStorage.ClearClipboardMode.WHEN_MINIMIZED,
        )

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        CompactDropdownField(
            value = clearClipboardModeLabel(currentMode),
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
            options.forEach { mode ->
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = clearClipboardModeLabel(mode),
                            subtitle = "",
                            selected = mode == currentMode,
                        )
                    },
                    onClick = {
                        onModeSelected(mode)
                        expanded = false
                    },
                    leadingIcon = {
                        if (mode == currentMode) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LockTimingDropdown(
    currentTiming: SecureStorage.LockTiming,
    onTimingSelected: (SecureStorage.LockTiming) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        CompactDropdownField(
            value = lockTimingLabel(currentTiming),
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
            SecureStorage.LockTiming.entries.forEach { timing ->
                IbisDropdownMenuItem(
                    text = {
                        DropdownOptionText(
                            title = lockTimingLabel(timing),
                            subtitle = "",
                            selected = timing == currentTiming,
                        )
                    },
                    onClick = {
                        onTimingSelected(timing)
                        expanded = false
                    },
                    leadingIcon = {
                        if (timing == currentTiming) {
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

@Composable
private fun SecuritySectionCard(
    title: String? = null,
    titleColor: Color = BitcoinOrange,
    content: @Composable ColumnScope.() -> Unit,
) {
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
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            content()
        }
    }
}

@Composable
private fun ToggleOptionText(
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    subtitleColor: Color = TextSecondary,
) {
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

/**
 * Sealed class for BIP39 mnemonic validation state in duress setup
 */
private sealed class DuressMnemonicValidation {
    data object NotChecked : DuressMnemonicValidation()

    data object Valid : DuressMnemonicValidation()

    data class ValidElectrum(val seedType: ElectrumSeedUtil.ElectrumSeedType) : DuressMnemonicValidation()

    data object Invalid : DuressMnemonicValidation()
}

/**
 * Duress PIN setup flow - create PIN -> confirm PIN -> configure decoy wallet -> enable
 */
@Composable
private fun DuressSetupScreen(
    currentSecurityMethod: SecureStorage.SecurityMethod,
    onDuressSet: (
        pin: String,
        config: WalletImportConfig,
    ) -> Unit,
    onBack: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) } // 1 = enter PIN, 2 = confirm PIN, 3 = seed phrase
    var error by remember { mutableStateOf<String?>(null) }
    val mustDifferWipe = stringResource(R.string.security_wipe_pin_must_differ_wipe)
    var walletName by remember { mutableStateOf("") }
    var seedSource by remember { mutableStateOf(DuressSeedSource.GENERATE) }
    var manualSeedPhraseField by remember { mutableStateOf(TextFieldValue("")) }
    var manualSeedPhraseFocused by remember { mutableStateOf(false) }
    val manualSeedPhrase = manualSeedPhraseField.text
    var generatedSeedPhrase by remember { mutableStateOf<String?>(null) }
    var selectedWordCount by remember { mutableStateOf(WordCount.WORDS12) }
    var duressDiceText by remember { mutableStateOf("") }
    var useDuressDice by remember { mutableStateOf(false) }
    val duressMinDiceRolls =
        remember(selectedWordCount) {
            Bip39ChecksumHelper.minGenerateDiceRolls(
                if (selectedWordCount == WordCount.WORDS12) 12 else 24,
            )
        }
    val duressDiceValid =
        !useDuressDice ||
            duressDiceText.isBlank() ||
            Bip39ChecksumHelper.isValidDiceRolls(duressDiceText, duressMinDiceRolls)
    var backedUpGeneratedSeed by remember { mutableStateOf(false) }
    var copiedGeneratedSeed by remember { mutableStateOf(false) }

    fun generateDuressSeed() {
        val entropy =
            if (useDuressDice) {
                Bip39ChecksumHelper.diceEntropyOrNull(
                    duressDiceText,
                    if (selectedWordCount == WordCount.WORDS12) 12 else 24,
                )
            } else {
                null
            }
        generatedSeedPhrase =
            if (entropy == null) {
                Mnemonic(selectedWordCount).toString()
            } else {
                Mnemonic.fromEntropy(entropy).toString()
            }
        backedUpGeneratedSeed = false
        copiedGeneratedSeed = false
    }
    var showAdvancedOptions by remember { mutableStateOf(false) }
    // Advanced (matching ImportWalletScreen pattern)
    var usePassphrase by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var useCustomPath by remember { mutableStateOf(false) }
    var customPath by remember { mutableStateOf("") }
    var useCustomFingerprint by remember { mutableStateOf(false) }
    var masterFingerprint by remember { mutableStateOf("") }
    var useCustomGapLimit by remember { mutableStateOf(false) }
    var gapLimitText by remember { mutableStateOf("") }
    val advancedOptionsBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showAdvancedOptions, "security_advanced")
    val customFingerprintBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useCustomFingerprint, "security_fingerprint")
    val passphraseBringIntoViewRequester =
        rememberBringIntoViewRequesterOnExpand(
            usePassphrase,
            "security_passphrase",
        )
    val customGapLimitBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useCustomGapLimit, "security_gap_limit")
    val customPathBringIntoViewRequester =
        rememberBringIntoViewRequesterOnExpand(
            useCustomPath,
            "security_path",
        )
    val duressDiceBringIntoViewRequester =
        rememberBringIntoViewRequesterOnExpand(
            useDuressDice,
            "security_dice",
        )

    // A passphrase or custom derivation path changes the wallet the generated seed derives into,
    // so the backup acknowledgement has to be given again for the final wallet shape.
    LaunchedEffect(usePassphrase, passphrase, useCustomPath, customPath) {
        backedUpGeneratedSeed = false
    }
    var selectedAddressType by remember { mutableStateOf(AddressType.SEGWIT) }
    val context = LocalContext.current
    val secureStorage = remember { SecureStorage.getInstance(context) }

    val bip39WordList = remember { QrFormatParser.getWordlist(context) }
    val bip39WordSet = remember { bip39WordList.toSet() }
    val bip39PrefixSet = remember { bip39WordSet.map { it.take(4) }.toSet() }
    val isGenerateMode = seedSource == DuressSeedSource.GENERATE
    val trimmedImportInput = manualSeedPhrase.trim()
    val unsupportedNonMainnetReason =
        remember(manualSeedPhrase) {
            BitcoinUtils.unsupportedNonMainnetReason(trimmedImportInput)
        }
    val isExtendedKey =
        trimmedImportInput.let {
            it.startsWith("xpub") || it.startsWith("ypub") ||
                it.startsWith("zpub") || it.startsWith("upub") ||
                it.startsWith("xprv") || it.startsWith("yprv") ||
                it.startsWith("zprv")
        }
    val isOriginPrefixed =
        trimmedImportInput.startsWith("[") && trimmedImportInput.contains("]") &&
            trimmedImportInput.substringAfter("]").let {
                it.startsWith("xpub") || it.startsWith("ypub") ||
                    it.startsWith("zpub") || it.startsWith("upub")
            }
    val isOutputDescriptor =
        listOf("pkh(", "wpkh(", "sh(wpkh(", "tr(", "wsh(", "sh(wsh(").any {
            trimmedImportInput.lowercase().startsWith(it)
        } && (
            trimmedImportInput.contains("xpub") ||
                trimmedImportInput.contains("ypub") ||
                trimmedImportInput.contains("zpub") ||
                trimmedImportInput.contains("xprv") ||
                trimmedImportInput.contains("zprv")
        )
    val isJsonFormat = trimmedImportInput.startsWith("{") && trimmedImportInput.endsWith("}")
    val isWatchOnlyKey = isExtendedKey || isOriginPrefixed || isOutputDescriptor || isJsonFormat
    val isWatchOnly =
        isWatchOnlyKey &&
            !trimmedImportInput.let {
                it.startsWith("xprv") || it.startsWith("yprv") ||
                    it.startsWith("zprv") ||
                    it.contains("xprv") || it.contains("yprv")
            }
    val isWifKey =
        remember(manualSeedPhrase) {
            val t = manualSeedPhrase.trim()
            val couldBeWif =
                (t.length == 52 && (t.startsWith("K") || t.startsWith("L"))) ||
                    (t.length == 51 && t.startsWith("5"))
            if (!couldBeWif) {
                false
            } else {
                try {
                    Descriptor("wpkh($t)", NetworkKind.MAIN)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
    val isBitcoinAddress =
        remember(manualSeedPhrase) {
            val t = manualSeedPhrase.trim()
            if (t.isBlank() || t.contains(" ")) {
                false
            } else {
                val looksLikeAddress =
                    t.startsWith("1") || t.startsWith("3") ||
                        t.startsWith("bc1q") || t.startsWith("bc1p")
                if (!looksLikeAddress) {
                    false
                } else {
                    try {
                        org.bitcoindevkit.Address(t, Network.BITCOIN)
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
            }
        }
    val detectedAddressType =
        remember(manualSeedPhrase) {
            when {
                trimmedImportInput.startsWith("1") -> AddressType.LEGACY
                trimmedImportInput.startsWith("3") -> AddressType.NESTED_SEGWIT
                trimmedImportInput.startsWith("bc1q") -> AddressType.SEGWIT
                trimmedImportInput.startsWith("bc1p") -> AddressType.TAPROOT
                else -> null
            }
        }
    val bareKeyPrefix =
        if (isOriginPrefixed) {
            trimmedImportInput.substringAfter("]").take(4)
        } else {
            trimmedImportInput.take(4)
        }
    val isSegwitVersionKey = bareKeyPrefix == "zpub"
    val isNestedSegwitVersionKey = bareKeyPrefix == "ypub"
    val versionKeyAllowedType =
        when {
            isSegwitVersionKey -> AddressType.SEGWIT
            isNestedSegwitVersionKey -> AddressType.NESTED_SEGWIT
            else -> null
        }
    val detectedDescriptorType =
        remember(manualSeedPhrase) {
            if (isOutputDescriptor) BitcoinUtils.detectDescriptorAddressType(trimmedImportInput) else null
        }
    val parsedFingerprint =
        remember(manualSeedPhrase) {
            """\[([a-fA-F0-9]{8})/""".toRegex().find(trimmedImportInput)?.groupValues?.get(1)?.lowercase()
        }
    val hasEmbeddedFingerprint = parsedFingerprint != null
    val suppressImportMnemonicValidation = isWifKey || isBitcoinAddress
    val importWords =
        if (!isExtendedKey && !isWatchOnlyKey && !suppressImportMnemonicValidation) {
            trimmedImportInput.split("\\s+".toRegex()).filter { it.isNotBlank() }
        } else {
            emptyList()
        }
    val wordCount = importWords.size
    val isValidWordCount = wordCount in listOf(12, 15, 18, 21, 24)
    val invalidWords =
        remember(manualSeedPhrase) {
            if (importWords.isNotEmpty()) {
                importWords.mapIndexedNotNull { index, word ->
                    when {
                        word.length < 4 -> null
                        word in bip39WordSet -> null
                        word.take(4) !in bip39PrefixSet -> index to word
                        else -> null
                    }
                }
            } else {
                emptyList()
            }
        }
    val seedEntryStatus: Pair<String, Color>? =
        when {
            invalidWords.isNotEmpty() -> {
                val display = invalidWords.take(3).joinToString(", ") { "\"${it.second}\"" }
                stringResource(R.string.duress_invalid_words_format, display) to ErrorRed
            }
            isValidWordCount -> pluralStringResource(
                R.plurals.import_seed_words_entered,
                wordCount,
                wordCount,
            ) to TextSecondary
            wordCount in 1..11 -> pluralStringResource(
                R.plurals.import_seed_words_entered,
                wordCount,
                wordCount,
            ) to TextSecondary
            wordCount > 11 -> pluralStringResource(
                R.plurals.import_seed_wrong_word_count,
                wordCount,
                wordCount,
            ) to ErrorRed
            else -> null
        }
    val allTypedWordsValid =
        importWords.isNotEmpty() && invalidWords.isEmpty() &&
            importWords.all { it in bip39WordSet }
    val mnemonicValidation =
        remember(manualSeedPhrase, isExtendedKey, isWatchOnlyKey, isValidWordCount, allTypedWordsValid) {
            if (!isExtendedKey && !isWatchOnlyKey && !suppressImportMnemonicValidation &&
                isValidWordCount && allTypedWordsValid
            ) {
                try {
                    Mnemonic.fromString(trimmedImportInput)
                    DuressMnemonicValidation.Valid
                } catch (_: Exception) {
                    val electrumType = ElectrumSeedUtil.getElectrumSeedType(trimmedImportInput)
                    if (electrumType != null) {
                        DuressMnemonicValidation.ValidElectrum(electrumType)
                    } else {
                        DuressMnemonicValidation.Invalid
                    }
                }
            } else {
                DuressMnemonicValidation.NotChecked
            }
        }
    val isElectrumSeed = mnemonicValidation is DuressMnemonicValidation.ValidElectrum
    val electrumSeedType = (mnemonicValidation as? DuressMnemonicValidation.ValidElectrum)?.seedType
    val isValidImportMnemonic =
        mnemonicValidation is DuressMnemonicValidation.Valid ||
            mnemonicValidation is DuressMnemonicValidation.ValidElectrum
    val isValidImportInput =
        unsupportedNonMainnetReason == null &&
            (isWatchOnlyKey || isExtendedKey || isValidImportMnemonic || isWifKey || isBitcoinAddress)
    val gapLimitInt = gapLimitText.toIntOrNull()
    val gapLimitValid = !useCustomGapLimit || gapLimitText.isEmpty() ||
        (gapLimitInt != null && gapLimitInt in 1..StoredWallet.MAX_GAP_LIMIT)
    val duressGapLimit =
        if (useCustomGapLimit && gapLimitText.isNotBlank()) {
            gapLimitInt?.coerceIn(1, StoredWallet.MAX_GAP_LIMIT) ?: StoredWallet.DEFAULT_GAP_LIMIT
        } else {
            StoredWallet.DEFAULT_GAP_LIMIT
        }
    val canEnableDuress =
        walletName.trim().isNotBlank() &&
            gapLimitValid &&
            if (isGenerateMode) {
                generatedSeedPhrase != null && backedUpGeneratedSeed
            } else {
                isValidImportInput
            }

    LaunchedEffect(isGenerateMode) {
        // Nested SegWit is import-only; a generate-mode decoy must never derive
        // a nested wallet, even if the user selected it while importing a seed.
        if (isGenerateMode && selectedAddressType == AddressType.NESTED_SEGWIT) {
            selectedAddressType = AddressType.SEGWIT
        }
    }

    LaunchedEffect(seedSource, isBitcoinAddress, detectedAddressType) {
        if (seedSource == DuressSeedSource.EXISTING &&
            isBitcoinAddress &&
            detectedAddressType != null &&
            selectedAddressType != detectedAddressType
        ) {
            selectedAddressType = detectedAddressType
        }
    }

    LaunchedEffect(seedSource, isSegwitVersionKey, isNestedSegwitVersionKey, detectedDescriptorType, versionKeyAllowedType) {
        if (seedSource == DuressSeedSource.EXISTING) {
            val target = detectedDescriptorType ?: versionKeyAllowedType
            if (target != null && selectedAddressType != target) {
                selectedAddressType = target
            }
        }
    }

    LaunchedEffect(seedSource, electrumSeedType) {
        if (seedSource == DuressSeedSource.EXISTING) {
            when (electrumSeedType) {
                ElectrumSeedUtil.ElectrumSeedType.STANDARD -> selectedAddressType = AddressType.LEGACY
                ElectrumSeedUtil.ElectrumSeedType.SEGWIT -> selectedAddressType = AddressType.SEGWIT
                null -> { }
            }
        }
    }

    LaunchedEffect(seedSource, isExtendedKey, isWatchOnly, hasEmbeddedFingerprint) {
        if (seedSource == DuressSeedSource.EXISTING && isExtendedKey && isWatchOnly && !hasEmbeddedFingerprint) {
            showAdvancedOptions = true
        }
    }

    LaunchedEffect(copiedGeneratedSeed) {
        if (copiedGeneratedSeed) {
            kotlinx.coroutines.delay(3000.milliseconds)
            copiedGeneratedSeed = false
        }
    }

    var generatedFingerprint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(generatedSeedPhrase, selectedAddressType, passphrase, usePassphrase) {
        val mnemonic = generatedSeedPhrase
        if (mnemonic != null) {
            generatedFingerprint =
                withContext(Dispatchers.Default) {
                    try {
                        val mnemonicObj = Mnemonic.fromString(mnemonic)
                        val pass = if (usePassphrase && passphrase.isNotBlank()) passphrase else null
                        val secretKey = DescriptorSecretKey(NetworkKind.MAIN, mnemonicObj, pass)
                        val descriptor =
                            when (selectedAddressType) {
                                AddressType.LEGACY -> Descriptor.newBip44(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                                AddressType.SEGWIT -> Descriptor.newBip84(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                                AddressType.NESTED_SEGWIT -> Descriptor.newBip49(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                                AddressType.TAPROOT -> Descriptor.newBip86(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                            }
                        """\[([a-fA-F0-9]{8})/""".toRegex()
                            .find(descriptor.toString())?.groupValues?.get(1)?.lowercase()
                    } catch (_: Exception) {
                        null
                    }
                }
        } else {
            generatedFingerprint = null
        }
    }

    if (step <= 2) {
        // PIN entry steps (reuses the same pattern as PinSetupScreen)
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(DarkBackground),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(IbisSpacing.ScreenGutter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        when (step) {
                            2 -> {
                                step = 1
                                confirmPin = ""
                                error = null
                            }
                            else -> onBack()
                        }
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.loc_cdfc6e09),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text =
                        if (step == 1) {
                            stringResource(R.string.loc_e6b56697)
                        } else {
                            stringResource(R.string.loc_66399ff4)
                        },
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text =
                        when (step) {
                            1 ->
                                stringResource(
                                    R.string.security_enter_pin_range_format,
                                    MIN_PIN_LENGTH,
                                    MAX_PIN_LENGTH,
                                )
                            else -> stringResource(R.string.loc_c3c70203)
                        },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary,
                )

                if (currentSecurityMethod == SecureStorage.SecurityMethod.BIOMETRIC) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loc_e624c41d),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // PIN dots
                val currentPin = if (step == 1) pin else confirmPin
                if (currentPin.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(currentPin.length) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(BitcoinOrange),
                            )
                        }
                    }
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Error message
            Box(
                modifier = Modifier.height(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

                PinNumberPad(
                    onNumberClick = { number ->
                        val maxLen = if (step == 2) pin.length else MAX_PIN_LENGTH
                        val curPin = if (step == 1) pin else confirmPin
                        if (curPin.length < maxLen) {
                            if (step == 1) {
                                pin += number
                                error = null
                            } else {
                                confirmPin += number
                                error = null
                            }
                        }
                    },
                    onBackspaceClick = {
                        if (step == 1 && pin.isNotEmpty()) {
                            pin = pin.dropLast(1)
                            error = null
                        } else if (step == 2 && confirmPin.isNotEmpty()) {
                            confirmPin = confirmPin.dropLast(1)
                            error = null
                        }
                    },
                    onConfirmClick =
                        when (step) {
                            1 ->
                                if (pin.length >= MIN_PIN_LENGTH) {
                                    {
                                        // Validate duress PIN != unlock / wipe PINs
                                        // Use non-mutating match helpers to avoid lockout counters.
                                        // The PIN hash survives switching to biometric (it is the
                                        // fallback), so check existence, not current method.
                                        when {
                                            secureStorage.hasPinCode() &&
                                                secureStorage.pinMatchesCurrent(pin) -> {
                                                error = "Must differ from your unlock PIN"
                                                pin = ""
                                            }
                                            secureStorage.pinMatchesWipe(pin) -> {
                                                error = mustDifferWipe
                                                pin = ""
                                            }
                                            else -> {
                                                step = 2
                                                error = null
                                            }
                                        }
                                    }
                                } else {
                                    null
                                }
                            2 ->
                                if (confirmPin.length == pin.length) {
                                    {
                                        if (pin == confirmPin) {
                                            step = 3
                                            error = null
                                        } else {
                                            error = "PINs don't match, try again"
                                            confirmPin = ""
                                        }
                                    }
                                } else {
                                    null
                                }
                            else -> null
                        },
                    confirmLabel = if (step == 1) "Next" else "Next",
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    } else {
        val generatedWords =
            remember(generatedSeedPhrase) {
                generatedSeedPhrase
                    ?.trim()
                    ?.split("\\s+".toRegex())
                    ?.filter { it.isNotBlank() }
                    ?: emptyList()
            }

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
                IconButton(onClick = {
                    step = 2
                    confirmPin = ""
                    error = null
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.loc_cdfc6e09),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.loc_ad46d69f),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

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
                    Text(
                        text = stringResource(R.string.loc_748eece4),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loc_d9194d2d),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DuressSeedSource.entries.forEach { option ->
                            DuressSegmentButton(
                                text =
                                    when (option) {
                                        DuressSeedSource.GENERATE -> stringResource(R.string.loc_027001ed)
                                        DuressSeedSource.EXISTING -> stringResource(R.string.loc_9ae2cb2b)
                                    },
                                isSelected = seedSource == option,
                                onClick = { seedSource = option },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loc_6e9ddcf4),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    IbisTextField(
                        value = walletName,
                        onValueChange = { walletName = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.loc_7bc49729),
                                color = TextSecondary.copy(alpha = 0.5f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors =
                            OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BitcoinOrange,
                                unfocusedBorderColor = BorderColor,
                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                cursorColor = BitcoinOrange,
                            ),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.loc_3213841a),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ScriptTypeDropdown(
                        options =
                            AddressType.entries.map { addressType ->
                                val enabled =
                                    if (isGenerateMode) {
                                        // Nested SegWit is import-only - never generate it.
                                        addressType != AddressType.NESTED_SEGWIT
                                    } else {
                                        !isElectrumSeed &&
                                            (versionKeyAllowedType == null || addressType == versionKeyAllowedType) &&
                                            !(detectedDescriptorType != null && addressType != detectedDescriptorType) &&
                                            !(isBitcoinAddress && detectedAddressType != null && addressType != detectedAddressType)
                                    }
                                ScriptTypeOption(
                                    value = addressType,
                                    title = addressType.selectorTitleText(),
                                    subtitle = addressType.descriptionText(),
                                    enabled = enabled,
                                )
                            },
                        selected = selectedAddressType,
                        onSelect = { selectedAddressType = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (seedSource == DuressSeedSource.GENERATE) {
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
                        Text(
                            text = stringResource(R.string.loc_e3b008f1),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DuressWordCountOption.entries.forEach { option ->
                                DuressSegmentButton(
                                    text = option.labelText(),
                                    isSelected = selectedWordCount == option.wordCount,
                                    onClick = {
                                        selectedWordCount = option.wordCount
                                        // Changing length starts a fresh seed, as in single-sig generation.
                                        generatedSeedPhrase = null
                                        backedUpGeneratedSeed = false
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = BorderColor)
                        if (generatedSeedPhrase == null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            IbisPrimaryButton(
                                onClick = { generateDuressSeed() },
                                enabled = duressDiceValid,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                                accentColor = BitcoinOrange,
                            ) {
                                Text(
                                    text = stringResource(R.string.loc_e3b008f1),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.height(16.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = DarkBackground),
                                border = BorderStroke(1.dp, BorderColor),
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
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.loc_47bc3f78),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        generatedFingerprint?.let { fp ->
                                            Text(
                                                text = stringResource(R.string.common_fingerprint_format, fp),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = BitcoinOrange,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    DuressSeedWordGrid(words = generatedWords)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedIconButton(
                                            onClick = {
                                                generatedSeedPhrase?.let {
                                                    SecureClipboard.copyAndScheduleClear(context, it)
                                                    copiedGeneratedSeed = true
                                                }
                                            },
                                            modifier = Modifier.size(40.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, BorderColor),
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ContentCopy,
                                                    contentDescription = if (copiedGeneratedSeed) "Copied" else "Copy seed phrase",
                                                    tint = if (copiedGeneratedSeed) SuccessGreen else TextSecondary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        OutlinedIconButton(
                                            onClick = { generateDuressSeed() },
                                            enabled = duressDiceValid,
                                            modifier = Modifier.size(40.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, BorderColor),
                                        ) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = stringResource(R.string.loc_7c63b77c),
                                                    tint = TextSecondary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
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
                            Text(
                                text = stringResource(R.string.loc_9ae2cb2b),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            seedEntryStatus?.let { (text, color) ->
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = color,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        // Named handler so suggestion chips route through exactly the
                        // typed-input path (normalization included), same as paste (M2).
                        val onManualSeedInput: (TextFieldValue) -> Unit = { input ->
                                    val trimmed = input.text.trim()
                                    val isKeyOrDescriptor =
                                        trimmed.let { text ->
                                            text.startsWith("xpub") || text.startsWith("ypub") ||
                                                text.startsWith("zpub") || text.startsWith("upub") ||
                                                text.startsWith("xprv") || text.startsWith("yprv") ||
                                                text.startsWith("zprv") ||
                                                text.startsWith("[") ||
                                                text.startsWith("{") ||
                                                listOf("pkh(", "wpkh(", "tr(", "sh(").any {
                                                    text.lowercase().startsWith(it)
                                                }
                                        }
                                    val isWifInput =
                                        trimmed.let { text ->
                                            (
                                                text.length <= 52 && text.isNotEmpty() &&
                                                    (text[0] == 'K' || text[0] == 'L' || text[0] == '5')
                                            ) && !text.contains(" ")
                                        }
                                    val isAddressInput =
                                        trimmed.let { text ->
                                            text.isNotEmpty() && !text.contains(" ") &&
                                                (text.startsWith("1") || text.startsWith("3") || text.startsWith("bc1"))
                                        }
                                    manualSeedPhraseField =
                                        if (isKeyOrDescriptor || isWifInput || isAddressInput) {
                                            input
                                        } else {
                                            val normalizedInput =
                                                QrFormatParser.expandAbbreviatedMnemonic(
                                                context,
                                                input.text.lowercase(),
                                            )
                                            input.copy(
                                                text = normalizedInput,
                                                selection =
                                                    TextRange(
                                                        input.selection.end.coerceAtMost(normalizedInput.length),
                                                    ),
                                            )
                                        }
                        }
                        SensitiveSeedIme {
                            IbisTextField(
                                value = manualSeedPhraseField,
                                onValueChange = onManualSeedInput,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .onFocusChanged { manualSeedPhraseFocused = it.isFocused },
                                placeholder = {
                                    Text(
                                        text = stringResource(R.string.loc_16bd0da2),
                                        color = TextSecondary,
                                    )
                                },
                                keyboardOptions = sensitiveSeedKeyboardOptions(),
                                shape = RoundedCornerShape(8.dp),
                                colors =
                                    OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BitcoinOrange,
                                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                        unfocusedBorderColor = BorderColor,
                                        cursorColor = BitcoinOrange,
                                    ),
                            )
                        }

                        Bip39SuggestionOverlay(
                            input = manualSeedPhrase,
                            wordlist = bip39WordList,
                            isFieldFocused = manualSeedPhraseFocused,
                            cursorPosition = manualSeedPhraseField.selection.start,
                            enabled = !isElectrumSeed && invalidWords.isEmpty(),
                            onWordSelected = { completedInput, cursor ->
                                onManualSeedInput(
                                    TextFieldValue(
                                        text = completedInput,
                                        selection = TextRange(cursor.coerceAtMost(completedInput.length)),
                                    ),
                                )
                            },
                        )

                        when {
                            unsupportedNonMainnetReason != null -> {
                                Text(
                                    text = unsupportedNonMainnetReason,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ErrorRed,
                                )
                            }
                            isJsonFormat -> {
                                Text(
                                    text = stringResource(R.string.loc_d5fabbff),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AccentTeal,
                                )
                            }
                            isOutputDescriptor -> {
                                Text(
                                    text =
                                        stringResource(
                                            if (hasEmbeddedFingerprint) {
                                                R.string.descriptor_with_origin
                                            } else {
                                                R.string.descriptor_detected
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AccentTeal,
                                )
                            }
                            isOriginPrefixed -> {
                                Text(
                                    text = stringResource(R.string.loc_c8579cd6),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AccentTeal,
                                )
                            }
                            isWatchOnly -> {
                                Column {
                                    Text(
                                        text = stringResource(R.string.loc_9dec0f67),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AccentTeal,
                                    )
                                    if (isExtendedKey && !hasEmbeddedFingerprint) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = stringResource(R.string.loc_396e66e1),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BitcoinOrange,
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        showAdvancedOptions = true
                                                        useCustomFingerprint = true
                                                    },
                                        )
                                    }
                                }
                            }
                            isWifKey -> {
                                Text(
                                    text = stringResource(R.string.loc_517ece75),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SuccessGreen,
                                )
                            }
                            isBitcoinAddress -> {
                                Text(
                                    text = stringResource(R.string.loc_541ee340),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AccentTeal,
                                )
                            }
                            isExtendedKey && !isWatchOnly -> {
                                Text(
                                    text = stringResource(R.string.loc_85e5fba3),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BitcoinOrange,
                                )
                            }
                            mnemonicValidation is DuressMnemonicValidation.ValidElectrum -> {
                                val seedLabel = mnemonicValidation.seedType.seedVariantLabel()
                                Text(
                                    text =
                                        pluralStringResource(
                                            R.plurals.common_electrum_seed_format,
                                            wordCount,
                                            seedLabel,
                                            wordCount,
                                        ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SuccessGreen,
                                )
                            }
                            isValidImportMnemonic -> {
                                Text(
                                    text = stringResource(R.string.loc_e7f0104f),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SuccessGreen,
                                )
                            }
                            mnemonicValidation is DuressMnemonicValidation.Invalid -> {
                                Text(
                                    text = stringResource(R.string.loc_964abaa1),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ErrorRed,
                                )
                            }
                        }

                        parsedFingerprint?.let { fp ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.common_fingerprint_format, fp),
                                style = MaterialTheme.typography.bodySmall,
                                color = BitcoinOrange,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = DarkCard),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        ExpandableSectionHeader(
                            text = stringResource(R.string.loc_20a1d916),
                            expanded = showAdvancedOptions,
                            onClick = { showAdvancedOptions = !showAdvancedOptions },
                            content = {
                            AnimatedVisibility(
                                visible = showAdvancedOptions,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                Column(
                                    modifier =
                                        Modifier
                                            .bringIntoViewRequester(advancedOptionsBringIntoViewRequester)
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp),
                                ) {
                                    Spacer(modifier = Modifier.height(4.dp))

                                    if (isGenerateMode) {
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(36.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { useDuressDice = !useDuressDice },
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Checkbox(
                                                checked = useDuressDice,
                                                onCheckedChange = { useDuressDice = it },
                                                colors =
                                                    CheckboxDefaults.colors(
                                                        checkedColor = BitcoinOrange,
                                                        uncheckedColor = TextSecondary,
                                                    ),
                                            )
                                            Text(
                                                text = stringResource(R.string.loc_4b7e2c19),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                            )
                                        }

                                        AnimatedVisibility(
                                            visible = useDuressDice,
                                            enter = expandVertically(),
                                            exit = shrinkVertically(),
                                        ) {
                                            Column(modifier = Modifier.bringIntoViewRequester(duressDiceBringIntoViewRequester)) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text =
                                                        pluralStringResource(
                                                            R.plurals.loc_8f1d6a33,
                                                            duressMinDiceRolls,
                                                            duressMinDiceRolls,
                                                        ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary,
                                                    modifier = Modifier.padding(start = 12.dp),
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                IbisTextField(
                                                    value = duressDiceText,
                                                    onValueChange = {
                                                        duressDiceText = it.filter { char -> char in '0'..'9' }
                                                    },
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .padding(start = 12.dp),
                                                    placeholder = {
                                                        Text(
                                                            stringResource(R.string.loc_71aa30d4),
                                                            color = TextSecondary.copy(alpha = 0.5f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                    singleLine = true,
                                                    isError = !duressDiceValid,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors =
                                                        OutlinedTextFieldDefaults.colors(
                                                            focusedBorderColor = BitcoinOrange,
                                                            unfocusedBorderColor = BorderColor,
                                                            focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                            unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                            cursorColor = BitcoinOrange,
                                                        ),
                                                )
                                                if (!duressDiceValid) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text =
                                                            pluralStringResource(
                                                                R.plurals.loc_2e9c5f07,
                                                                duressMinDiceRolls,
                                                                duressMinDiceRolls,
                                                            ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = ErrorRed,
                                                        modifier = Modifier.padding(start = 12.dp),
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                            }
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = seedSource == DuressSeedSource.EXISTING && isWatchOnly,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column {
                                            Row(
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .height(36.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .clickable { useCustomFingerprint = !useCustomFingerprint },
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Checkbox(
                                                    checked = useCustomFingerprint,
                                                    onCheckedChange = { useCustomFingerprint = it },
                                                    colors =
                                                        CheckboxDefaults.colors(
                                                            checkedColor = BitcoinOrange,
                                                            uncheckedColor = TextSecondary,
                                                        ),
                                                )
                                                Text(
                                                    text = stringResource(R.string.loc_a7557fbf),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                )
                                            }

                                            AnimatedVisibility(
                                                visible = useCustomFingerprint,
                                                enter = expandVertically(),
                                                exit = shrinkVertically(),
                                            ) {
                                                Column(modifier = Modifier.bringIntoViewRequester(customFingerprintBringIntoViewRequester)) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    IbisTextField(
                                                        value = masterFingerprint,
                                                        onValueChange = { input ->
                                                            masterFingerprint =
                                                                input.filter {
                                                                    it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F'
                                                                }.take(8).lowercase()
                                                        },
                                                        modifier =
                                                            Modifier
                                                                .fillMaxWidth()
                                                                .padding(start = 12.dp),
                                                        placeholder = {
                                                            Text(
                                                                stringResource(R.string.loc_70352f41),
                                                                color = TextSecondary.copy(alpha = 0.5f),
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(8.dp),
                                                        colors =
                                                            OutlinedTextFieldDefaults.colors(
                                                                focusedBorderColor = BitcoinOrange,
                                                                unfocusedBorderColor = BorderColor,
                                                                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                                unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                                cursorColor = BitcoinOrange,
                                                            ),
                                                        isError = masterFingerprint.isNotEmpty() && masterFingerprint.length != 8,
                                                    )
                                                    if (masterFingerprint.isNotEmpty() && masterFingerprint.length != 8) {
                                                        Text(
                                                            text = stringResource(R.string.loc_161165a5),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = ErrorRed,
                                                            modifier = Modifier.padding(start = 12.dp),
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = !(seedSource == DuressSeedSource.EXISTING && isExtendedKey)) {
                                                    usePassphrase = !usePassphrase
                                                },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = usePassphrase,
                                            onCheckedChange = { usePassphrase = it },
                                            colors =
                                                CheckboxDefaults.colors(
                                                    checkedColor = BitcoinOrange,
                                                    uncheckedColor = TextSecondary,
                                                ),
                                            enabled = !(seedSource == DuressSeedSource.EXISTING && isExtendedKey),
                                        )
                                        Text(
                                            text = stringResource(R.string.loc_75923525),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color =
                                                if (seedSource == DuressSeedSource.EXISTING && isExtendedKey) {
                                                    TextSecondary.copy(alpha = 0.5f)
                                                } else {
                                                    MaterialTheme.colorScheme.onBackground
                                                },
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = usePassphrase && !(seedSource == DuressSeedSource.EXISTING && isExtendedKey),
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column(modifier = Modifier.bringIntoViewRequester(passphraseBringIntoViewRequester)) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            IbisTextField(
                                                value = passphrase,
                                                onValueChange = { passphrase = it },
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp),
                                                placeholder = {
                                                    Text(
                                                        stringResource(R.string.loc_e8a4f395),
                                                        color = TextSecondary.copy(alpha = 0.5f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                visualTransformation =
                                                    if (showPassphrase) {
                                                        VisualTransformation.None
                                                    } else {
                                                        PasswordVisualTransformation()
                                                    },
                                                keyboardOptions =
                                                    KeyboardOptions(
                                                        autoCorrectEnabled = false,
                                                        keyboardType = KeyboardType.Password,
                                                    ),
                                                trailingIcon = {
                                                    FieldIconButton(onClick = { showPassphrase = !showPassphrase }) {
                                                        Icon(
                                                            imageVector =
                                                                if (showPassphrase) {
                                                                    Icons.Default.Visibility
                                                                } else {
                                                                    Icons.Default.VisibilityOff
                                                                },
                                                            contentDescription = null,
                                                            tint = TextSecondary,
                                                        )
                                                    }
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(8.dp),
                                                colors =
                                                    OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = BitcoinOrange,
                                                        unfocusedBorderColor = BorderColor,
                                                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                        cursorColor = BitcoinOrange,
                                                    ),
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                    }

                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    useCustomPath = !useCustomPath
                                                },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = useCustomPath,
                                            onCheckedChange = { useCustomPath = it },
                                            colors =
                                                CheckboxDefaults.colors(
                                                    checkedColor = BitcoinOrange,
                                                    uncheckedColor = TextSecondary,
                                                ),
                                        )
                                        Text(
                                            text = stringResource(R.string.loc_01fca34c),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                    }

                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { useCustomGapLimit = !useCustomGapLimit },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = useCustomGapLimit,
                                            onCheckedChange = { useCustomGapLimit = it },
                                            colors =
                                                CheckboxDefaults.colors(
                                                    checkedColor = BitcoinOrange,
                                                    uncheckedColor = TextSecondary,
                                                ),
                                        )
                                        Text(
                                            text = stringResource(R.string.loc_894dedef),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                    }

                                    AnimatedVisibility(
                                        visible = useCustomGapLimit,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column(modifier = Modifier.bringIntoViewRequester(customGapLimitBringIntoViewRequester)) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            IbisTextField(
                                                value = gapLimitText,
                                                onValueChange = { value ->
                                                    if (value.isEmpty() || value.all { it.isDigit() }) {
                                                        gapLimitText = value
                                                    }
                                                },
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp),
                                                placeholder = {
                                                    Text(
                                                        "${StoredWallet.DEFAULT_GAP_LIMIT}",
                                                        color = TextSecondary.copy(alpha = 0.5f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                singleLine = true,
                                                isError = gapLimitText.isNotEmpty() && !gapLimitValid,
                                                supportingText = {
                                                    Text(
                                                        stringResource(R.string.loc_87c9f231),
                                                        color = TextSecondary.copy(alpha = 0.5f),
                                                    )
                                                },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = RoundedCornerShape(8.dp),
                                                colors =
                                                    OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = BitcoinOrange,
                                                        unfocusedBorderColor = BorderColor,
                                                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                        cursorColor = BitcoinOrange,
                                                    ),
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = useCustomPath,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column(modifier = Modifier.bringIntoViewRequester(customPathBringIntoViewRequester)) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            IbisTextField(
                                                value = customPath,
                                                onValueChange = { customPath = it },
                                                modifier =
                                                    Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 12.dp),
                                                placeholder = {
                                                    Text(
                                                        selectedAddressType.defaultPath,
                                                        color = TextSecondary.copy(alpha = 0.5f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                singleLine = true,
                                                shape = RoundedCornerShape(8.dp),
                                                colors =
                                                    OutlinedTextFieldDefaults.colors(
                                                        focusedBorderColor = BitcoinOrange,
                                                        unfocusedBorderColor = BorderColor,
                                                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                                        cursorColor = BitcoinOrange,
                                                    ),
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                    }
                                }
                            }
                            },
                        )
                    }

                    // Keeps the collapsed card balanced: 4dp under the header plus 8dp here.
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (isGenerateMode && generatedSeedPhrase != null) {
                Spacer(modifier = Modifier.height(8.dp))

                // The backup acknowledgement sits directly above the enable button, after the
                // passphrase / derivation options that decide what must actually be backed up.
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors =
                        CardDefaults.cardColors(
                            containerColor =
                                if (backedUpGeneratedSeed) {
                                    SuccessGreen.copy(alpha = 0.12f)
                                } else {
                                    BitcoinOrange.copy(alpha = 0.12f)
                                },
                        ),
                    border = BorderStroke(1.dp, if (backedUpGeneratedSeed) SuccessGreen else BitcoinOrange),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { backedUpGeneratedSeed = !backedUpGeneratedSeed }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = backedUpGeneratedSeed,
                            onCheckedChange = { backedUpGeneratedSeed = it },
                            colors =
                                CheckboxDefaults.colors(
                                    checkedColor = BitcoinOrange,
                                    uncheckedColor = TextSecondary,
                                ),
                        )
                        Text(
                            text = stringResource(R.string.loc_77aacbaf),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            IbisPrimaryButton(
                onClick = {
                    val passphraseValue = if (usePassphrase && passphrase.isNotBlank()) passphrase else null
                    val customPathValue = if (useCustomPath && customPath.isNotBlank()) customPath else null
                    val config =
                        if (seedSource == DuressSeedSource.GENERATE) {
                            WalletImportConfig(
                                name = walletName.trim(),
                                keyMaterial = generatedSeedPhrase!!,
                                addressType = selectedAddressType,
                                passphrase = passphraseValue,
                                customDerivationPath = customPathValue,
                                network = WalletNetwork.BITCOIN,
                                gapLimit = duressGapLimit,
                            )
                        } else {
                            val fingerprintValue =
                                parsedFingerprint
                                    ?: if (useCustomFingerprint && masterFingerprint.length == 8) {
                                        masterFingerprint
                                    } else if (isWatchOnly) {
                                        "00000000"
                                    } else {
                                        null
                                    }
                            val seedFormat =
                                when (electrumSeedType) {
                                    ElectrumSeedUtil.ElectrumSeedType.STANDARD -> SeedFormat.ELECTRUM_STANDARD
                                    ElectrumSeedUtil.ElectrumSeedType.SEGWIT -> SeedFormat.ELECTRUM_SEGWIT
                                    null -> SeedFormat.BIP39
                                }
                            WalletImportConfig(
                                name = walletName.trim(),
                                keyMaterial = trimmedImportInput,
                                addressType = selectedAddressType,
                                passphrase = passphraseValue,
                                customDerivationPath = customPathValue,
                                network = WalletNetwork.BITCOIN,
                                isWatchOnly = isWatchOnly || isBitcoinAddress,
                                masterFingerprint = fingerprintValue,
                                seedFormat = seedFormat,
                                gapLimit = duressGapLimit,
                            )
                        }
                    onDuressSet(pin, config)
                },
                enabled = canEnableDuress,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                accentColor = BitcoinOrange,
            ) {
                Text(
                    text = stringResource(R.string.loc_189d09c6),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DuressSegmentButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val backgroundColor =
        when {
            !enabled -> DarkSurfaceVariant
            isSelected -> BitcoinOrange.copy(alpha = 0.18f)
            else -> DarkCard
        }
    val contentColor =
        when {
            !enabled -> TextSecondary.copy(alpha = 0.5f)
            isSelected -> MaterialTheme.colorScheme.onBackground
            else -> TextSecondary
        }
    val borderColor =
        when {
            !enabled -> BorderColor.copy(alpha = 0.5f)
            isSelected -> BitcoinOrange
            else -> BorderColor
        }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier
                .height(40.dp),
        shape = RoundedCornerShape(8.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun DuressSeedWordGrid(words: List<String>) {
    val half = (words.size + 1) / 2

    Column(modifier = Modifier.fillMaxWidth()) {
        for (i in 0 until half) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    DuressSeedWordItem(index = i + 1, word = words[i])
                }
                val rightIndex = i + half
                if (rightIndex < words.size) {
                    Box(modifier = Modifier.weight(1f)) {
                        DuressSeedWordItem(
                            index = rightIndex + 1,
                            word = words[rightIndex],
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DuressSeedWordItem(
    index: Int,
    word: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$index.",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary.copy(alpha = 0.6f),
            modifier = Modifier.width(24.dp),
        )
        Text(
            text = word,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

private const val MIN_CLOAK_CODE_LENGTH = 4
private const val MAX_CLOAK_CODE_LENGTH = 12

/**
 * Setup screen for the cloak mode unlock code.
 * Two-step flow - enter code -> confirm code.
 */
@Composable
private fun CloakCodeSetupScreen(
    onCodeSet: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val secureStorage = remember { SecureStorage.getInstance(context) }
    var code by remember { mutableStateOf("") }
    var confirmCode by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(1) } // 1 = enter code, 2 = confirm code
    var error by remember { mutableStateOf<String?>(null) }
    val mustDifferWipe = stringResource(R.string.security_wipe_pin_must_differ_wipe)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(IbisSpacing.ScreenGutter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header with back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = {
                    if (step == 2) {
                        step = 1
                        confirmCode = ""
                        error = null
                    } else {
                        onBack()
                    }
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.loc_cdfc6e09),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text =
                    if (step == 1) {
                        stringResource(R.string.security_cloak_setup_title)
                    } else {
                        stringResource(R.string.security_cloak_confirm_title)
                    },
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text =
                    stringResource(
                        R.string.security_enter_pin_range_format,
                        MIN_CLOAK_CODE_LENGTH,
                        MAX_CLOAK_CODE_LENGTH,
                    ),
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.security_cloak_setup_unlock_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.security_cloak_setup_wipe_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = ErrorRed,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )

            Spacer(modifier = Modifier.height(24.dp))

            // PIN dots indicator
            val currentCode = if (step == 1) code else confirmCode
            if (currentCode.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(currentCode.length) {
                        Box(
                            modifier =
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(BitcoinOrange),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Error message
            Box(
                modifier = Modifier.height(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Number pad
            PinNumberPad(
                onNumberClick = { number ->
                    val maxLen = if (step == 2) code.length else MAX_CLOAK_CODE_LENGTH
                    val activeCode = if (step == 1) code else confirmCode
                    if (activeCode.length < maxLen) {
                        if (step == 1) {
                            code += number
                            error = null
                        } else {
                            confirmCode += number
                            error = null
                        }
                    }
                },
                onBackspaceClick = {
                    if (step == 1 && code.isNotEmpty()) {
                        code = code.dropLast(1)
                        error = null
                    } else if (step == 2 && confirmCode.isNotEmpty()) {
                        confirmCode = confirmCode.dropLast(1)
                        error = null
                    }
                },
                onConfirmClick =
                    when (step) {
                        1 ->
                            if (code.length >= MIN_CLOAK_CODE_LENGTH) {
                                {
                                    if (secureStorage.pinMatchesWipe(code)) {
                                        error = mustDifferWipe
                                        code = ""
                                    } else {
                                        step = 2
                                        error = null
                                    }
                                }
                            } else {
                                null
                            }
                        2 ->
                            if (confirmCode.length == code.length) {
                                {
                                    if (code == confirmCode) {
                                        onCodeSet(code)
                                    } else {
                                        error = "Pin doesn't match, try again"
                                        confirmCode = ""
                                    }
                                }
                            } else {
                                null
                            }
                        else -> null
                    },
                confirmLabel = if (step == 1) "Next" else "Enable",
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
