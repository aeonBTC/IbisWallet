package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.data.model.WalletImportConfig
import github.aeonbtc.ibiswallet.data.model.WalletNetwork
import github.aeonbtc.ibiswallet.ui.components.ExpandableSectionHeader
import github.aeonbtc.ibiswallet.ui.components.FieldIconButton
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeDropdown
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeOption
import github.aeonbtc.ibiswallet.ui.components.SeedQrDialog
import github.aeonbtc.ibiswallet.ui.components.rememberBringIntoViewRequesterOnExpand
import github.aeonbtc.ibiswallet.ui.localization.descriptionText
import github.aeonbtc.ibiswallet.ui.localization.localizedTitle
import github.aeonbtc.ibiswallet.ui.localization.selectorTitleText
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.util.Bip39ChecksumHelper
import github.aeonbtc.ibiswallet.util.SecureClipboard
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bitcoindevkit.Descriptor
import org.bitcoindevkit.DescriptorSecretKey
import org.bitcoindevkit.KeychainKind
import org.bitcoindevkit.Mnemonic
import org.bitcoindevkit.NetworkKind
import org.bitcoindevkit.WordCount

@Composable
fun GenerateWalletScreen(
    onGenerate: (config: WalletImportConfig) -> Unit,
    onOpenMultisigWizard: () -> Unit = {},
    onBack: () -> Unit,
    existingWalletNames: List<String> = emptyList(),
    isLoading: Boolean = false,
    error: String? = null,
) {
    val context = LocalContext.current

    var walletName by remember { mutableStateOf("") }
    var selectedAddressType by remember { mutableStateOf(AddressType.SEGWIT) }
    var selectedWordCount by remember { mutableStateOf(WordCount.WORDS12) }

    // Advanced
    var showAdvancedOptions by remember { mutableStateOf(false) }
    var usePassphrase by remember { mutableStateOf(false) }
    var passphrase by remember { mutableStateOf("") }
    var showPassphrase by remember { mutableStateOf(false) }
    var useCustomPath by remember { mutableStateOf(false) }
    var customPath by remember { mutableStateOf("") }
    val advancedOptionsBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(showAdvancedOptions, "generate_advanced")
    val passphraseBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(usePassphrase, "generate_passphrase")
    val customPathBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useCustomPath, "generate_path")

    // Generation state
    var generatedMnemonic by remember { mutableStateOf<String?>(null) }
    var backedUp by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var showSeedQr by remember { mutableStateOf(false) }
    var diceText by remember { mutableStateOf("") }
    var useDice by remember { mutableStateOf(false) }
    val diceBringIntoViewRequester = rememberBringIntoViewRequesterOnExpand(useDice, "generate_dice")

    val createWalletBringIntoViewRequester =
        rememberBringIntoViewRequesterOnExpand(generatedMnemonic != null, "generate_create_wallet", delayMs = 260L)

    val minDiceRolls =
        remember(selectedWordCount) {
            Bip39ChecksumHelper.minGenerateDiceRolls(
                if (selectedWordCount == WordCount.WORDS12) 12 else 24,
            )
        }
    val diceValid =
        !useDice ||
            diceText.isBlank() ||
            Bip39ChecksumHelper.isValidDiceRolls(diceText, minDiceRolls)

    // Reset copied state after 3 seconds
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(3000.milliseconds)
            copied = false
        }
    }

    // A passphrase or custom derivation path changes the wallet the seed derives into, so the
    // backup acknowledgement has to be given again for the final wallet shape.
    LaunchedEffect(usePassphrase, passphrase, useCustomPath, customPath) {
        backedUp = false
    }

    // Generate mnemonic using BDK. Dice is opt-in from Advanced: with it enabled the entered
    // rolls derive entropy solely from the rolls (dice-only, no phone randomness mixed in);
    // otherwise the platform CSPRNG is used.
    fun generateMnemonic() {
        val entropy =
            if (useDice) {
                Bip39ChecksumHelper.diceEntropyOrNull(
                    diceText,
                    if (selectedWordCount == WordCount.WORDS12) 12 else 24,
                )
            } else {
                null
            }
        val mnemonic =
            if (entropy == null) {
                Mnemonic(selectedWordCount)
            } else {
                Mnemonic.fromEntropy(entropy)
            }
        generatedMnemonic = mnemonic.toString()
        backedUp = false
        copied = false
    }

    val words = generatedMnemonic?.trim()?.split("\\s+".toRegex()) ?: emptyList()

    // Dynamically derive master fingerprint from generated mnemonic
    var derivedFingerprint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(generatedMnemonic, selectedAddressType, passphrase, usePassphrase) {
        val mnemonic = generatedMnemonic
        if (mnemonic != null) {
            derivedFingerprint =
                withContext(Dispatchers.Default) {
                    try {
                        val mnemonicObj = Mnemonic.fromString(mnemonic)
                        val pass = if (usePassphrase && passphrase.isNotBlank()) passphrase else null
                        val secretKey = DescriptorSecretKey(NetworkKind.MAIN, mnemonicObj, pass)
                        val descriptor =
                            when (selectedAddressType) {
                                AddressType.LEGACY -> Descriptor.newBip44(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                                AddressType.SEGWIT -> Descriptor.newBip84(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                                AddressType.NESTED_SEGWIT ->
                                    throw IllegalStateException("Nested SegWit wallets are import-only")
                                AddressType.TAPROOT -> Descriptor.newBip86(secretKey, KeychainKind.EXTERNAL, NetworkKind.MAIN)
                            }
                        """\[([a-fA-F0-9]{8})/""".toRegex()
                            .find(descriptor.toString())?.groupValues?.get(1)?.lowercase()
                    } catch (_: Exception) {
                        null
                    }
                }
        } else {
            derivedFingerprint = null
        }
    }

    // Auto-generate wallet name based on address type with incremental suffix
    val autoWalletName =
        remember(selectedAddressType, existingWalletNames, context) {
            val base = selectedAddressType.localizedTitle(context)
            val count =
                existingWalletNames.count { name ->
                    name == base || name.matches(Regex("${Regex.escape(base)}_(\\d+)"))
                }
            if (count == 0) base else "${base}_${count + 1}"
        }

    val canCreate = generatedMnemonic != null && backedUp && !isLoading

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
                text = stringResource(R.string.loc_6227ec5e),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Text(
            text = stringResource(R.string.loc_748eece4),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Main form card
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

                // Script type (legacy, segwit, taproot; nested is import-only).
                Text(
                    text = stringResource(R.string.multisig_wizard_script_type),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                ScriptTypeDropdown(
                    options =
                        listOf(
                            AddressType.LEGACY,
                            AddressType.SEGWIT,
                            AddressType.TAPROOT,
                        ).map { addressType ->
                            ScriptTypeOption(
                                value = addressType,
                                title = addressType.selectorTitleText(),
                                subtitle = addressType.descriptionText(),
                            )
                        },
                    selected = selectedAddressType,
                    onSelect = { selectedAddressType = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.loc_24d8d452),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WordCountOption.entries.forEach { option ->
                        GenerateSegmentButton(
                            text = option.labelText(),
                            isSelected = selectedWordCount == option.wordCount,
                            onClick = {
                                selectedWordCount = option.wordCount
                                generatedMnemonic = null
                                backedUp = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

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
                                // Use dice rolls for entropy
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { useDice = !useDice },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = useDice,
                                        onCheckedChange = { useDice = it },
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
                                    visible = useDice,
                                    enter = expandVertically(),
                                    exit = shrinkVertically(),
                                ) {
                                    Column(modifier = Modifier.bringIntoViewRequester(diceBringIntoViewRequester)) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text =
                                                pluralStringResource(
                                                    R.plurals.loc_8f1d6a33,
                                                    minDiceRolls,
                                                    minDiceRolls,
                                                ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            modifier = Modifier.padding(start = 12.dp),
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        IbisTextField(
                                            value = diceText,
                                            onValueChange = { diceText = it.filter { char -> char in '0'..'9' } },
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
                                            isError = !diceValid,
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
                                        if (!diceValid) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text =
                                                    pluralStringResource(
                                                        R.plurals.loc_2e9c5f07,
                                                        minDiceRolls,
                                                        minDiceRolls,
                                                    ),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ErrorRed,
                                                modifier = Modifier.padding(start = 12.dp),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }

                                // Use BIP39 Passphrase
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { usePassphrase = !usePassphrase },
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
                                    )
                                    Text(
                                        text = stringResource(R.string.loc_75923525),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                }

                                AnimatedVisibility(
                                    visible = usePassphrase,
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
                                            .height(36.dp)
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
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    },
                )

                // 12dp on both sides of the divider so it sits evenly between the options
                // above and the generate action below.
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(12.dp))

                if (generatedMnemonic == null) {
                    IbisPrimaryButton(
                        onClick = { generateMnemonic() },
                        enabled = diceValid,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.loc_e3b008f1),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                } else {
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth(),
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
                                    text = stringResource(R.string.loc_0c25a130),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                derivedFingerprint?.let { fp ->
                                    Text(
                                        text = stringResource(R.string.common_fingerprint_format, fp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BitcoinOrange,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            SeedWordGrid(words = words)
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedIconButton(
                                    onClick = {
                                        generatedMnemonic?.let {
                                            SecureClipboard.copyAndScheduleClear(
                                                context,
                                                it,
                                            )
                                            copied = true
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
                                            contentDescription =
                                                if (copied) {
                                                    stringResource(R.string.loc_5d00536d)
                                                } else {
                                                    stringResource(R.string.loc_fceb7ead)
                                                },
                                            tint = if (copied) SuccessGreen else TextSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OutlinedIconButton(
                                        onClick = { generateMnemonic() },
                                        enabled = diceValid,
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
                                                contentDescription = stringResource(R.string.multisig_wizard_regenerate),
                                                tint = if (diceValid) TextSecondary else TextSecondary.copy(alpha = 0.35f),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }

                                OutlinedIconButton(
                                    onClick = { showSeedQr = true },
                                    modifier = Modifier.size(40.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, BorderColor),
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.QrCode2,
                                            contentDescription = stringResource(R.string.seed_qr_content_description),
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

        if (generatedMnemonic != null) {
            Spacer(modifier = Modifier.height(8.dp))

            // The backup acknowledgement sits directly above Create Wallet, after the
            // passphrase / derivation options that decide what must actually be backed up.
            Card(
                modifier =
                    Modifier
                        .fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            if (backedUp) {
                                SuccessGreen.copy(alpha = 0.12f)
                            } else {
                                BitcoinOrange.copy(alpha = 0.12f)
                            },
                    ),
                border = BorderStroke(1.dp, if (backedUp) SuccessGreen else BitcoinOrange),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { backedUp = !backedUp }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = backedUp,
                        onCheckedChange = { backedUp = it },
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

        // Create Wallet button
        IbisPrimaryButton(
            onClick = {
                val passphraseValue = if (usePassphrase && passphrase.isNotBlank()) passphrase else null
                val customPathValue = if (useCustomPath && customPath.isNotBlank()) customPath else null
                val finalName = walletName.trim().ifBlank { autoWalletName }
                val config =
                    WalletImportConfig(
                        name = finalName,
                        keyMaterial = generatedMnemonic!!,
                        addressType = selectedAddressType,
                        passphrase = passphraseValue,
                        customDerivationPath = customPathValue,
                        network = WalletNetwork.BITCOIN,
                    )
                onGenerate(config)
            },
            enabled = canCreate,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .bringIntoViewRequester(createWalletBringIntoViewRequester),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = BitcoinOrange,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(
                    text = stringResource(R.string.loc_e81bc2a8),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }

        // Error message
        if (error != null) {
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
                    text = error,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(IbisSpacing.OrDividerGap))

        // ── or ──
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
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.multisig_generate_entry_desc),
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))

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
                text = stringResource(R.string.multisig_generate_entry),
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showSeedQr) {
        generatedMnemonic?.let { seed ->
            SeedQrDialog(seed = seed, onDismiss = { showSeedQr = false })
        }
    }
}


@Composable
private fun SeedWordGrid(words: List<String>) {
    val half = (words.size + 1) / 2
    Column(modifier = Modifier.fillMaxWidth()) {
        for (i in 0 until half) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    SeedWordItem(index = i + 1, word = words[i])
                }
                val rightIndex = i + half
                if (rightIndex < words.size) {
                    Box(modifier = Modifier.weight(1f)) {
                        SeedWordItem(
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
private fun SeedWordItem(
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

@Composable
private fun GenerateSegmentButton(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = if (isSelected) BitcoinOrange.copy(alpha = 0.18f) else DarkSurfaceVariant
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onBackground else TextSecondary
    val borderColor = if (isSelected) BitcoinOrange else BorderColor

    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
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

private enum class WordCountOption(val wordCount: WordCount) {
    TWELVE(WordCount.WORDS12),
    TWENTY_FOUR(WordCount.WORDS24),
}

@Composable
private fun WordCountOption.labelText(): String =
    when (this) {
        WordCountOption.TWELVE -> stringResource(R.string.loc_a34ad456)
        WordCountOption.TWENTY_FOUR -> stringResource(R.string.loc_4e15e68f)
    }
