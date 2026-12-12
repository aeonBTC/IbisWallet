package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.data.model.SeedFormat
import github.aeonbtc.ibiswallet.data.model.StoredWallet
import github.aeonbtc.ibiswallet.data.model.WalletImportConfig
import github.aeonbtc.ibiswallet.data.model.WalletNetwork
import github.aeonbtc.ibiswallet.ui.components.Bip39SuggestionOverlay
import github.aeonbtc.ibiswallet.ui.components.ExpandableSectionHeader
import github.aeonbtc.ibiswallet.ui.components.FieldIconButton
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.ImportQrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.fieldCornerInset
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeDropdown
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeOption
import github.aeonbtc.ibiswallet.ui.components.SensitiveSeedIme
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.components.sensitiveSeedKeyboardOptions
import github.aeonbtc.ibiswallet.ui.localization.descriptionText
import github.aeonbtc.ibiswallet.ui.localization.localizedTitle
import github.aeonbtc.ibiswallet.ui.localization.selectorTitleText
import github.aeonbtc.ibiswallet.ui.localization.seedVariantLabel
import github.aeonbtc.ibiswallet.ui.theme.AccentTeal
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.BitcoinUtils
import github.aeonbtc.ibiswallet.util.ElectrumSeedUtil
import github.aeonbtc.ibiswallet.util.ImportInputPolicy
import github.aeonbtc.ibiswallet.util.MultisigWalletParser
import github.aeonbtc.ibiswallet.util.QrFormatParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bitcoindevkit.Descriptor
import org.bitcoindevkit.DescriptorSecretKey
import org.bitcoindevkit.KeychainKind
import org.bitcoindevkit.Mnemonic
import org.bitcoindevkit.Network
import org.bitcoindevkit.NetworkKind

@Composable
fun ImportWalletScreen(
    onImport: (config: WalletImportConfig) -> Unit,
    onImportLiquidWatchOnly: (name: String, ctDescriptor: String, gapLimit: Int) -> Unit = { _, _, _ -> },
    onOpenMultisigWizard: () -> Unit = {},
    onBack: () -> Unit,
    prefillResult: String? = null,
    onChecksumResultConsumed: () -> Unit = {},
    existingWalletNames: List<String> = emptyList(),
    isLoading: Boolean = false,
    error: String? = null,
) {
    var walletName by remember { mutableStateOf("") }
    var selectedAddressType by remember { mutableStateOf(AddressType.SEGWIT) }
    var keyMaterialField by remember { mutableStateOf(TextFieldValue("")) }
    var keyMaterialFocused by remember { mutableStateOf(false) }
    val keyMaterial = keyMaterialField.text

    // QR scanner state
    var showQrScanner by remember { mutableStateOf(false) }
    var scannerError by remember { mutableStateOf<String?>(null) }
    val qrParseError = stringResource(R.string.import_qr_parse_error)

    // Prefill from the checksum helper screen (consumed once applied)
    LaunchedEffect(prefillResult) {
        val result = prefillResult?.trim().orEmpty()
        if (result.isNotEmpty() && result != keyMaterialField.text.trim()) {
            keyMaterialField =
                TextFieldValue(
                    text = result,
                    selection = TextRange(result.length),
                )
            scannerError = null
            onChecksumResultConsumed()
        }
    }

    // Multisig wallets are imported by the dedicated wizard, never here.
    val context = LocalContext.current

    // Advanced
    var showAdvancedOptions by remember { mutableStateOf(false) }
    var usePassphrase by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var useCustomPath by remember { mutableStateOf(false) }
    var customPath by remember { mutableStateOf("") }
    var useCustomFingerprint by remember { mutableStateOf(false) }
    var masterFingerprint by remember { mutableStateOf("") }
    var useCustomGapLimit by remember { mutableStateOf(false) }
    var gapLimitText by remember { mutableStateOf("") }
    var birthdayText by remember { mutableStateOf("") }
    val advancedOptionsBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showAdvancedOptions, "import_advanced")
    val customFingerprintBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useCustomFingerprint, "import_fingerprint")
    val passphraseBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(usePassphrase, "import_passphrase")
    val customPathBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useCustomPath, "import_path")
    val customGapLimitBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useCustomGapLimit, "import_gap_limit")

    // Determine if input is seed phrase, extended key, output descriptor, WIF key, or address
    val trimmedInput = keyMaterial.trim()
    val unsupportedNonMainnetReason =
        remember(keyMaterial) {
            BitcoinUtils.unsupportedNonMainnetReason(trimmedInput)
        }
    val isExtendedKey =
        trimmedInput.let {
            it.startsWith("xpub") || it.startsWith("ypub") ||
                it.startsWith("zpub") || it.startsWith("upub") ||
                it.startsWith("xprv") || it.startsWith("yprv") ||
                it.startsWith("zprv")
        }
    // Also detect [fingerprint/path]xpub and output descriptor formats
    val isOriginPrefixed =
        trimmedInput.startsWith("[") && trimmedInput.contains("]") &&
            trimmedInput.substringAfter("]").let {
                it.startsWith("xpub") || it.startsWith("ypub") ||
                    it.startsWith("zpub") || it.startsWith("upub")
            }
    val isOutputDescriptor =
        listOf("pkh(", "wpkh(", "sh(wpkh(", "tr(", "wsh(", "sh(wsh(").any {
            trimmedInput.lowercase().startsWith(it)
        } && (
            trimmedInput.contains("xpub") || trimmedInput.contains("zpub") ||
                trimmedInput.contains("ypub")
        )
    // Detect ColdCard/Specter JSON format
    val isJsonFormat = trimmedInput.startsWith("{") && trimmedInput.endsWith("}")

    val liquidDescriptorLines =
        remember(keyMaterial) {
            trimmedInput.lineSequence()
                .map { BitcoinUtils.stripDescriptorChecksum(it).trim() }
                .filter { it.isNotBlank() }
                .toList()
        }
    val looksLikeLiquidDescriptorInput =
        liquidDescriptorLines.isNotEmpty() &&
            liquidDescriptorLines.all { it.lowercase().startsWith("ct(") }
    val normalizedLiquidDescriptor =
        remember(keyMaterial) {
            BitcoinUtils.normalizeLiquidDescriptorInput(trimmedInput)
        }
    val isLiquidCtDescriptor = normalizedLiquidDescriptor != null
    // Multisig configs are only accepted by the dedicated import wizard. Detect
    // every format the parser can accept so this screen can refuse them with a
    // pointer instead of importing a quorum it cannot sign for.
    val isMultisigInput =
        remember(trimmedInput) {
            trimmedInput.isNotBlank() &&
                (
                    MultisigWalletParser.looksLikeMultisig(trimmedInput) ||
                        MultisigWalletParser.parse(trimmedInput) != null
                )
        }
    val liquidDescriptorError =
        when {
            liquidDescriptorLines.size > 1 && looksLikeLiquidDescriptorInput && normalizedLiquidDescriptor == null ->
                stringResource(R.string.loc_74b37443)
            looksLikeLiquidDescriptorInput &&
                normalizedLiquidDescriptor == null &&
                trimmedInput.endsWith(")") ->
                stringResource(R.string.loc_a8d202fe)
            else -> null
        }

    val isWatchOnlyKey =
        isExtendedKey || isOriginPrefixed || isOutputDescriptor || isJsonFormat ||
            looksLikeLiquidDescriptorInput
    val isWatchOnly =
        isWatchOnlyKey &&
            !BitcoinUtils.isExtendedPrivateKeyMaterial(trimmedInput)

    // Detect WIF private key (K/L/5 for mainnet)
    val isWifKey =
        remember(keyMaterial) {
            val t = keyMaterial.trim()
            val couldBeWif =
                (t.length == 52 && (t[0] == 'K' || t[0] == 'L')) ||
                    (t.length == 51 && t[0] == '5')
            if (!couldBeWif) {
                false
            } else {
                try {
                    // Validate Base58Check via BDK descriptor parse (fast, no network)
                    Descriptor("wpkh($t)", NetworkKind.MAIN)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }

    // Detect single Bitcoin address (1..., 3..., bc1q..., bc1p...)
    val isBitcoinAddress =
        remember(keyMaterial) {
            val t = keyMaterial.trim()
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

    // Auto-detect address type for single addresses
    val detectedAddressType =
        remember(keyMaterial) {
            val t = keyMaterial.trim()
            when {
                t.startsWith("1") -> AddressType.LEGACY
                t.startsWith("3") -> AddressType.NESTED_SEGWIT
                t.startsWith("bc1q") -> AddressType.SEGWIT
                t.startsWith("bc1p") -> AddressType.TAPROOT
                else -> null
            }
        }

    // Auto-switch address type when a single address is detected
    if (isBitcoinAddress && detectedAddressType != null && selectedAddressType != detectedAddressType) {
        selectedAddressType = detectedAddressType
    }

    // Detect the key prefix for the bare key (after origin bracket if present)
    // zpub implies native SegWit, ypub implies nested SegWit.
    val bareKeyPrefix =
        if (isOriginPrefixed) {
            trimmedInput.substringAfter("]").take(4)
        } else {
            trimmedInput.take(4)
        }
    val isSegwitVersionKey = bareKeyPrefix == "zpub"
    val isNestedSegwitVersionKey = bareKeyPrefix == "ypub"
    val versionKeyAllowedType =
        when {
            isSegwitVersionKey -> AddressType.SEGWIT
            isNestedSegwitVersionKey -> AddressType.NESTED_SEGWIT
            else -> null
        }

    // Auto-switch to the script type implied by a full descriptor or SLIP-132 prefix.
    val detectedDescriptorType =
        remember(keyMaterial) {
            if (isOutputDescriptor) BitcoinUtils.detectDescriptorAddressType(trimmedInput) else null
        }
    when {
        detectedDescriptorType != null && selectedAddressType != detectedDescriptorType ->
            selectedAddressType = detectedDescriptorType
        isNestedSegwitVersionKey && selectedAddressType != AddressType.NESTED_SEGWIT ->
            selectedAddressType = AddressType.NESTED_SEGWIT
        isSegwitVersionKey && selectedAddressType != AddressType.SEGWIT ->
            selectedAddressType = AddressType.SEGWIT
    }

    // Auto-extract fingerprint from origin-prefixed or descriptor input
    val parsedFingerprint =
        remember(keyMaterial) {
            """\[([a-fA-F0-9]{8})/""".toRegex().find(trimmedInput)?.groupValues?.get(1)?.lowercase()
        }
    val hasEmbeddedFingerprint = parsedFingerprint != null

    // Auto-open Advanced when bare xpub/zpub has no master fingerprint
    LaunchedEffect(isExtendedKey, isWatchOnly, hasEmbeddedFingerprint) {
        if (isExtendedKey && isWatchOnly && !hasEmbeddedFingerprint) {
            showAdvancedOptions = true
        }
    }

    val suppressMnemonicValidation = isWifKey || isBitcoinAddress

    // Validate seed phrase word count
    val words =
        if (!isExtendedKey && !isWatchOnlyKey && !suppressMnemonicValidation) {
            keyMaterial.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        } else {
            emptyList()
        }
    val wordCount = words.size
    val isValidWordCount = wordCount in listOf(12, 15, 18, 21, 24)

    // Validate words against BIP39 wordlist using the 4-character prefix rule.
    // BIP39 guarantees the first 4 chars uniquely identify each word, so we can
    // check validity as soon as 4 characters are typed - no need to wait for space.
    // Words with <4 chars are skipped (still being typed).
    val bip39WordList = remember { QrFormatParser.getWordlist(context) }
    val bip39WordSet = remember { bip39WordList.toSet() }
    val bip39PrefixSet = remember { bip39WordSet.map { it.take(4) }.toSet() }
    val invalidWords =
        remember(keyMaterial) {
            if (words.isNotEmpty()) {
                words.mapIndexedNotNull { index, word ->
                    when {
                        word.length < 4 -> null // Still typing, don't flag yet
                        word in bip39WordSet -> null // Exact match
                        word.take(4) !in bip39PrefixSet -> index to word // No BIP39 word starts with these 4 chars
                        else -> null // Prefix matches a valid word, user may still be typing
                    }
                }
            } else {
                emptyList()
            }
        }
    val seedEntryStatus: Pair<String, Color>? =
        when {
            invalidWords.isNotEmpty() -> {
                val badWords = invalidWords.take(3).joinToString(", ") { "\"${it.second}\"" }
                val moreCount = invalidWords.size - 3
                val moreSuffix =
                    if (moreCount > 0) {
                        pluralStringResource(R.plurals.import_seed_invalid_more, moreCount, moreCount)
                    } else {
                        ""
                    }
                val title =
                    pluralStringResource(
                        R.plurals.import_seed_invalid_title,
                        invalidWords.size,
                        invalidWords.size,
                    )
                stringResource(R.string.import_seed_invalid_line, title, badWords, moreSuffix) to ErrorRed
            }
            isValidWordCount -> pluralStringResource(R.plurals.import_seed_words_entered, wordCount, wordCount) to TextSecondary
            wordCount in 1..11 ->
                pluralStringResource(R.plurals.import_seed_words_entered, wordCount, wordCount) to TextSecondary
            wordCount > 11 ->
                pluralStringResource(R.plurals.import_seed_wrong_word_count, wordCount, wordCount) to ErrorRed
            else -> null
        }

    // Check if all words with 4+ chars have valid prefixes (for enabling mnemonic check)
    val allTypedWordsValid =
        words.isNotEmpty() && invalidWords.isEmpty() &&
            words.all { it in bip39WordSet }

    // Full mnemonic validation - try BIP39 first, then Electrum native seed detection.
    // Only runs when word count is valid and every word is a complete BIP39 word.
    val mnemonicValidation =
        remember(keyMaterial) {
            if (!isExtendedKey && !suppressMnemonicValidation && isValidWordCount && allTypedWordsValid) {
                try {
                    Mnemonic.fromString(keyMaterial.trim())
                    MnemonicValidation.Valid
                } catch (_: Exception) {
                    // BIP39 checksum failed - check if it's an Electrum native seed
                    val electrumType = ElectrumSeedUtil.getElectrumSeedType(keyMaterial.trim())
                    if (electrumType != null) {
                        MnemonicValidation.ValidElectrum(electrumType)
                    } else {
                        MnemonicValidation.Invalid
                    }
                }
            } else {
                MnemonicValidation.NotChecked
            }
        }
    val isValidMnemonic = mnemonicValidation is MnemonicValidation.Valid ||
        mnemonicValidation is MnemonicValidation.ValidElectrum

    val isValidInput =
        unsupportedNonMainnetReason == null &&
            !isMultisigInput &&
            (isWatchOnlyKey || isExtendedKey || isValidMnemonic || isWifKey || isBitcoinAddress || isLiquidCtDescriptor)

    // Auto-generate wallet name based on input type with incremental suffix
    val addressTypeTitle = selectedAddressType.localizedTitle(context)
    val autoWalletBase =
        when {
            isLiquidCtDescriptor -> stringResource(R.string.loc_c821b501)
            isBitcoinAddress ->
                stringResource(R.string.wallet_auto_name_watch_format, addressTypeTitle)
            isWifKey ->
                stringResource(R.string.wallet_auto_name_key_format, addressTypeTitle)
            else -> addressTypeTitle
        }
    val autoWalletName =
        remember(autoWalletBase, existingWalletNames) {
            val count =
                existingWalletNames.count { name ->
                    name == autoWalletBase ||
                        name.matches(Regex("${Regex.escape(autoWalletBase)}_(\\d+)"))
                }
            if (count == 0) autoWalletBase else "${autoWalletBase}_${count + 1}"
        }

    // Track whether address type is locked by Electrum seed detection
    val isElectrumSeed = mnemonicValidation is MnemonicValidation.ValidElectrum
    val electrumSeedType = (mnemonicValidation as? MnemonicValidation.ValidElectrum)?.seedType

    // Auto-select the correct address type when Electrum seed is detected
    LaunchedEffect(electrumSeedType) {
        when (electrumSeedType) {
            ElectrumSeedUtil.ElectrumSeedType.STANDARD -> selectedAddressType = AddressType.LEGACY
            ElectrumSeedUtil.ElectrumSeedType.SEGWIT -> selectedAddressType = AddressType.SEGWIT
            null -> { /* no change */ }
        }
    }

    val canImport = keyMaterial.isNotBlank() && isValidInput && !isLoading

    // Dynamically derive master fingerprint
    var derivedFingerprint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(keyMaterial, selectedAddressType, passphrase, usePassphrase, isValidMnemonic, parsedFingerprint) {
        when {
            // For xpubs/descriptors with embedded fingerprint, use the parsed value
            parsedFingerprint != null -> {
                derivedFingerprint = parsedFingerprint
            }
            // For Electrum seeds, derive fingerprint using Electrum key stretching
            isElectrumSeed -> {
                derivedFingerprint =
                    withContext(Dispatchers.Default) {
                        try {
                            val pass = if (usePassphrase && passphrase.isNotBlank()) passphrase else null
                            val seed = ElectrumSeedUtil.mnemonicToSeed(keyMaterial.trim(), pass)
                            ElectrumSeedUtil.computeMasterFingerprint(seed)
                        } catch (_: Exception) {
                            null
                        }
                    }
            }
            // For valid BIP39 seed phrases, derive from mnemonic
            mnemonicValidation is MnemonicValidation.Valid -> {
                derivedFingerprint =
                    withContext(Dispatchers.Default) {
                        try {
                            val mnemonicObj = Mnemonic.fromString(keyMaterial.trim())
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
            }
            else -> {
                derivedFingerprint = null
            }
        }
    }

    // Get derivation path to use
    // QR Scanner Dialog - supports single-frame, animated UR, and all key formats
    if (showQrScanner) {
        ImportQrScannerDialog(
            preferredAddressType = selectedAddressType,
            onCodeScanned = { scannedText ->
                // The ImportQrScannerDialog already handles UR decoding internally.
                // For non-UR content, run through QrFormatParser for SeedQR/CompactSeedQR.
                try {
                    val parsedKeyMaterial = QrFormatParser.parseWalletQr(context, scannedText, selectedAddressType)
                    keyMaterialField =
                        TextFieldValue(
                            text = parsedKeyMaterial,
                            selection = TextRange(parsedKeyMaterial.length),
                        )
                    scannerError = null
                    showQrScanner = false
                } catch (e: IllegalArgumentException) {
                    scannerError = e.message ?: qrParseError
                    showQrScanner = false
                }
            },
            onDismiss = { showQrScanner = false },
        )
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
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
                text = stringResource(R.string.loc_aeabc606),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Text(
            text = stringResource(R.string.loc_748eece4),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Main card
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
                // Wallet Name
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
                    placeholder = { Text(autoWalletName, color = TextSecondary.copy(alpha = 0.5f), maxLines = 1, overflow = TextOverflow.Ellipsis) },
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

                Spacer(modifier = Modifier.height(16.dp))

                // Script type selection (ordered legacy, nested, segwit, taproot).
                Text(
                    text = stringResource(R.string.multisig_wizard_script_type),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                val addressTypes =
                    listOf(
                        AddressType.LEGACY,
                        AddressType.NESTED_SEGWIT,
                        AddressType.SEGWIT,
                        AddressType.TAPROOT,
                    )
                ScriptTypeDropdown(
                    options =
                        addressTypes.map { addressType ->
                            val enabled =
                                !isElectrumSeed &&
                                    (versionKeyAllowedType == null || addressType == versionKeyAllowedType) &&
                                    !(detectedDescriptorType != null && addressType != detectedDescriptorType) &&
                                    !(isBitcoinAddress && detectedAddressType != null && addressType != detectedAddressType)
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

                Spacer(modifier = Modifier.height(16.dp))

                // Seed Phrase / Extended Key / WIF / Address Input
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.import_field_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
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
                Spacer(modifier = Modifier.height(6.dp))
                val onKeyMaterialInput: (TextFieldValue) -> Unit =
                    onKeyMaterialInput@{ input ->
                        scannerError = null
                        val trimmed = input.text.trim()
                        // Keys, output descriptors, and JSON exports are case-sensitive
                        // (Base58); only seed phrases get lowercased and expanded.
                        val isKeyOrDescriptor = ImportInputPolicy.preservesCase(trimmed)
                        // WIF private keys - K/L/5 (mainnet)
                        val isWifInput =
                            trimmed.let { text ->
                                (
                                    text.length <= 52 && text.isNotEmpty() &&
                                        (
                                            text[0] == 'K' || text[0] == 'L' || text[0] == '5'
                                        )
                                ) &&
                                    !text.contains(" ")
                            }
                        // Bitcoin addresses (Base58/Bech32)
                        val isAddressInput =
                            trimmed.let { text ->
                                text.isNotEmpty() && !text.contains(" ") &&
                                    (
                                        text.startsWith("1") || text.startsWith("3") ||
                                            text.startsWith("bc1")
                                    )
                            }
                        keyMaterialField =
                            if (isKeyOrDescriptor || isWifInput || isAddressInput) {
                                input // Preserve case for keys/descriptors/addresses (Base58/Bech32 encoded)
                            } else {
                                // Lowercase for seed phrases, then expand abbreviated BIP39
                                // words (e.g. ColdCard exports first 4 letters of each word)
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
                Box(modifier = Modifier.fillMaxWidth()) {
                    SensitiveSeedIme {
                        IbisTextField(
                            value = keyMaterialField,
                            onValueChange = onKeyMaterialInput,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .onFocusChanged { keyMaterialFocused = it.isFocused },
                            shape = RoundedCornerShape(8.dp),
                            placeholder = {
                                Text(
                                    stringResource(R.string.loc_f986ec47),
                                    color = TextSecondary.copy(alpha = 0.5f),
                                )
                            },
                            keyboardOptions = sensitiveSeedKeyboardOptions(),
                            colors =
                                OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BitcoinOrange,
                                    unfocusedBorderColor = BorderColor,
                                    focusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
                                    cursorColor = BitcoinOrange,
                                ),
                        )
                    }
                    ScanPasteIcons(
                        onScan = { showQrScanner = true },
                        onPaste = { text ->
                            onKeyMaterialInput(
                                TextFieldValue(
                                    text = text,
                                    selection = TextRange(text.length),
                                ),
                            )
                        },
                        tint = BitcoinOrange,
                        scanContentDescription = stringResource(R.string.loc_59b2cdc5),
                        modifier =
                            Modifier
                                .align(Alignment.BottomEnd)
                                .fieldCornerInset(),
                    )
                }

                // Route chip taps through the same handler as typed/pasted input so
                // normalization (lowercase + abbreviated expansion) and error clearing
                // apply identically (M2). Suggestions stay off once the input is
                // recognizably not BIP39 - e.g. an Electrum seed (L1).
                Bip39SuggestionOverlay(
                    input = keyMaterial,
                    wordlist = bip39WordList,
                    isFieldFocused = keyMaterialFocused,
                    cursorPosition = keyMaterialField.selection.start,
                    enabled =
                        mnemonicValidation !is MnemonicValidation.ValidElectrum && invalidWords.isEmpty(),
                    onWordSelected = { completedInput, cursor ->
                        onKeyMaterialInput(
                            TextFieldValue(
                                text = completedInput,
                                selection = TextRange(cursor.coerceAtMost(completedInput.length)),
                            ),
                        )
                    },
                )

                // Input validation feedback
                if (keyMaterial.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        when {
                            isMultisigInput -> {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onOpenMultisigWizard() },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.import_multisig_wizard_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BitcoinOrange,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = stringResource(R.string.import_multisig_open_wizard),
                                        tint = BitcoinOrange,
                                        modifier =
                                            Modifier
                                                .padding(start = 4.dp)
                                                .size(20.dp),
                                    )
                                }
                            }
                            isJsonFormat -> {
                                Text(
                                    text = stringResource(R.string.loc_d5fabbff),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentTeal,
                                )
                            }
                            looksLikeLiquidDescriptorInput -> {
                                Text(
                                    text = stringResource(R.string.loc_c43dbb42),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentTeal,
                                )
                            }
                            isOutputDescriptor -> {
                                Text(
                                    text =
                                        stringResource(
                                            if (hasEmbeddedFingerprint) {
                                                R.string.loc_26b5e032
                                            } else {
                                                R.string.loc_c329d1ef
                                            },
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentTeal,
                                )
                            }
                            isOriginPrefixed -> {
                                Text(
                                    text = stringResource(R.string.loc_c8579cd6),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentTeal,
                                )
                            }
                            isWatchOnly -> {
                                Column {
                                    Text(
                                        text = stringResource(R.string.loc_9dec0f67),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AccentTeal,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    if (isExtendedKey && !hasEmbeddedFingerprint) {
                                        Text(
                                            text = stringResource(R.string.loc_daea11b1),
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
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                )
                            }
                            isBitcoinAddress -> {
                                Text(
                                    text = stringResource(R.string.loc_541ee340),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccentTeal,
                                )
                            }
                            isExtendedKey && !isWatchOnly -> {
                                Text(
                                    text = stringResource(R.string.loc_85e5fba3),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BitcoinOrange,
                                )
                            }
                            mnemonicValidation is MnemonicValidation.ValidElectrum -> {
                                val seedLabel = mnemonicValidation.seedType.seedVariantLabel()
                                Text(
                                    text =
                                        pluralStringResource(
                                            R.plurals.common_electrum_seed_format,
                                            wordCount,
                                            seedLabel,
                                            wordCount,
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                )
                            }
                            isValidMnemonic -> {
                                Text(
                                    text = stringResource(R.string.loc_e7f0104f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                )
                            }
                            isValidWordCount && mnemonicValidation is MnemonicValidation.Invalid -> {
                                Text(
                                    text = stringResource(R.string.loc_964abaa1),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                )
                            }
                        }
                        if (!isMultisigInput) {
                            derivedFingerprint?.let { fp ->
                                Text(
                                    text = stringResource(R.string.common_fingerprint_format, fp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BitcoinOrange,
                                )
                            }
                        }
                    }
                }

                // Advanced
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
                                        .fillMaxWidth(),
                            ) {
                                Spacer(modifier = Modifier.height(4.dp))

                                // Origin info warning + Master Fingerprint (only for watch-only)
                                AnimatedVisibility(
                                    visible = isWatchOnly,
                                    enter = expandVertically(),
                                    exit = shrinkVertically(),
                                ) {
                                    Column {
                                        // Show warning when bare xpub is entered without origin info
                                        Row(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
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

                                // Use BIP39 Passphrase
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = !isExtendedKey) { usePassphrase = !usePassphrase },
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
                                        enabled = !isExtendedKey,
                                    )
                                    Text(
                                        text = stringResource(R.string.loc_75923525),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color =
                                            if (isExtendedKey) {
                                                TextSecondary.copy(alpha = 0.5f)
                                            } else {
                                                MaterialTheme.colorScheme.onBackground
                                            },
                                    )
                                }

                                // Passphrase field
                                AnimatedVisibility(
                                    visible = usePassphrase && !isExtendedKey,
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

                                // Use Custom Derivation Path
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { useCustomPath = !useCustomPath },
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

                                // Custom path field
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

                                // Set Custom Gap Limit
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(40.dp)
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

                                // Gap limit field
                                AnimatedVisibility(
                                    visible = useCustomGapLimit,
                                    enter = expandVertically(),
                                    exit = shrinkVertically(),
                                ) {
                                    Column(modifier = Modifier.bringIntoViewRequester(customGapLimitBringIntoViewRequester)) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        val gapLimitInt = gapLimitText.toIntOrNull()
                                        val gapLimitValid = gapLimitText.isEmpty() ||
                                            (gapLimitInt != null && gapLimitInt in 1..StoredWallet.MAX_GAP_LIMIT)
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

                                // Birthday height - optional, used as the default
                                // Silent Payments scan start for this wallet.
                                Spacer(modifier = Modifier.height(12.dp))
                                IbisTextField(
                                    value = birthdayText,
                                    onValueChange = { value ->
                                        if (value.isEmpty() || value.all { it.isDigit() }) {
                                            birthdayText = value
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    title = stringResource(R.string.birthday_title),
                                    placeholder = {
                                        Text(
                                            stringResource(R.string.birthday_placeholder),
                                            color = TextSecondary.copy(alpha = 0.5f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    singleLine = true,
                                    supportingText = {
                                        Text(
                                            text = stringResource(R.string.birthday_hint),
                                            color = TextSecondary.copy(alpha = 0.5f),
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(8.dp),
                                    colors =
                                        OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = BitcoinOrange,
                                            unfocusedBorderColor = BorderColor,
                                            cursorColor = BitcoinOrange,
                                        ),
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    },
                )
            }
        }

        val displayError =
            unsupportedNonMainnetReason ?: liquidDescriptorError ?: scannerError ?: error
        if (displayError != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor = ErrorRed.copy(alpha = 0.1f),
                    ),
            ) {
                Text(
                    text = displayError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Import button
        IbisPrimaryButton(
            onClick = {
                val finalName = walletName.trim().ifBlank { autoWalletName }
                val customGapLimit =
                    if (useCustomGapLimit && gapLimitText.isNotBlank()) {
                        gapLimitText.toIntOrNull()?.coerceIn(1, StoredWallet.MAX_GAP_LIMIT)
                            ?: StoredWallet.DEFAULT_GAP_LIMIT
                    } else {
                        StoredWallet.DEFAULT_GAP_LIMIT
                    }

                if (isLiquidCtDescriptor) {
                    onImportLiquidWatchOnly(finalName, normalizedLiquidDescriptor, customGapLimit)
                    return@IbisPrimaryButton
                }

                val passphraseValue = if (usePassphrase && passphrase.isNotBlank()) passphrase else null
                val customPathValue = if (useCustomPath && customPath.isNotBlank()) customPath else null

                val fingerprintValue =
                    parsedFingerprint
                        ?: if (useCustomFingerprint && masterFingerprint.length == 8) {
                            masterFingerprint
                        } else if (isWatchOnly) {
                            "00000000"
                        } else {
                            null
                        }

                val seedFormat = when (electrumSeedType) {
                    ElectrumSeedUtil.ElectrumSeedType.STANDARD -> SeedFormat.ELECTRUM_STANDARD
                    ElectrumSeedUtil.ElectrumSeedType.SEGWIT -> SeedFormat.ELECTRUM_SEGWIT
                    null -> SeedFormat.BIP39
                }

                val config =
                    WalletImportConfig(
                        name = finalName,
                        keyMaterial = keyMaterial.trim(),
                        addressType = selectedAddressType,
                        passphrase = passphraseValue,
                        customDerivationPath = customPathValue,
                        network = WalletNetwork.BITCOIN,
                        isWatchOnly = isWatchOnly || isBitcoinAddress,
                        masterFingerprint = fingerprintValue,
                        seedFormat = seedFormat,
                        gapLimit = customGapLimit,
                        birthdayHeight = birthdayText.toIntOrNull()?.takeIf { it > 0 },
                    )
                onImport(config)
            },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            enabled = canImport,
            accentColor = if (isLiquidCtDescriptor) AccentTeal else BitcoinOrange,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = if (isLiquidCtDescriptor) AccentTeal else BitcoinOrange,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text =
                        when {
                            isLiquidCtDescriptor -> stringResource(R.string.loc_a016ef65)
                            isBitcoinAddress -> stringResource(R.string.loc_fd030147)
                            isWifKey -> stringResource(R.string.loc_5ab1fed3)
                            else -> stringResource(R.string.loc_aeabc606)
                        },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Spacer(modifier = Modifier.height(IbisSpacing.OrDividerGap))

        // Divider
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = BorderColor,
            )
            Text(
                text = stringResource(R.string.loc_1db77587),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = BorderColor,
            )
        }

        Spacer(modifier = Modifier.height(IbisSpacing.OrDividerGap))

        Text(
            text = stringResource(R.string.loc_255d09fd),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(R.string.loc_7999830a),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Single full-width action: multisig import lives in its own wizard so this
        // screen never has to parse or attach quorum keys.
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IbisButton(
                onClick = onOpenMultisigWizard,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Construction,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.multisig_build_option),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Mnemonic validation state
 */
private sealed class MnemonicValidation {
    data object NotChecked : MnemonicValidation()

    /** Valid BIP39 seed phrase */
    data object Valid : MnemonicValidation()

    /** Valid Electrum native seed phrase */
    data class ValidElectrum(val seedType: ElectrumSeedUtil.ElectrumSeedType) : MnemonicValidation()

    data object Invalid : MnemonicValidation()
}
