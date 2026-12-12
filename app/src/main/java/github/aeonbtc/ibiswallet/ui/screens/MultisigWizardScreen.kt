package github.aeonbtc.ibiswallet.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.data.model.MultisigCosigner
import github.aeonbtc.ibiswallet.data.model.MultisigScriptType
import github.aeonbtc.ibiswallet.data.model.MultisigWalletConfig
import github.aeonbtc.ibiswallet.data.model.StoredWallet
import github.aeonbtc.ibiswallet.data.model.WalletImportConfig
import github.aeonbtc.ibiswallet.data.model.WalletNetwork
import github.aeonbtc.ibiswallet.ui.components.ExpandableSectionHeader
import github.aeonbtc.ibiswallet.ui.components.CompactDropdownField
import github.aeonbtc.ibiswallet.ui.components.DropdownOptionText
import github.aeonbtc.ibiswallet.ui.components.FieldIconButton
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisConfirmDialog
import github.aeonbtc.ibiswallet.ui.components.IbisDropdownMenuItem
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.ImportQrScannerDialog
import github.aeonbtc.ibiswallet.ui.components.fieldCornerInset
import github.aeonbtc.ibiswallet.ui.components.ScanPasteIcons
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeDropdown
import github.aeonbtc.ibiswallet.ui.components.ScriptTypeOption
import github.aeonbtc.ibiswallet.ui.components.SeedQrDialog
import github.aeonbtc.ibiswallet.ui.localization.titleText
import github.aeonbtc.ibiswallet.ui.components.TextQrDialog
import github.aeonbtc.ibiswallet.ui.components.SensitiveSeedIme
import github.aeonbtc.ibiswallet.ui.components.sensitiveSeedKeyboardOptions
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
import github.aeonbtc.ibiswallet.util.Bip39ChecksumHelper
import github.aeonbtc.ibiswallet.util.InputLimits
import github.aeonbtc.ibiswallet.util.MultisigWalletParser
import github.aeonbtc.ibiswallet.util.MultisigWizardSupport
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.util.readBytesWithLimit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.bitcoindevkit.Mnemonic
import org.bitcoindevkit.WordCount

/** Wallet entry offered as a "this device" cosigner. */
data class MultisigSignerWallet(
    val id: String,
    val name: String,
)

private enum class WizardStep { WALLET, KEYS, REVIEW }

/**
 * IMPORT - rebuild an existing quorum. All script types are available because the
 * vault already exists and may be legacy or nested SegWit.
 * GENERATE - create a brand-new native-SegWit quorum and export its config.
 */
enum class MultisigWizardMode { IMPORT, GENERATE }

/**
 * IMPORT key sources. XPUB pastes an extended public key (watch-only for that
 * cosigner). SEED and WALLET derive the key on this device, so that cosigner
 * signs here. DEVICE - GENERATE mode only - is the cosigner this phone signs
 * with; NEW_SIGNER is a seed generated for a cosigner who signs elsewhere -
 * only its xpub is used and the seed is shown once, then discarded.
 */
private enum class SlotKind { XPUB, SEED, WALLET, DEVICE, NEW_SIGNER }

/** IMPORT entry method: paste a full config, or build the quorum manually. */
private enum class EntryMethod { PASTE, MANUAL }

private data class CosignerSlot(
    val kind: SlotKind = SlotKind.XPUB,
    val externalText: String = "",
    /**
     * Cosigner this slot must reproduce when the quorum came from a pasted
     * config. A seed or wallet key attached to the slot is only accepted when
     * it derives to this exact xpub.
     */
    val expected: MultisigCosigner? = null,
    val walletId: String? = null,
    val seedText: String = "",
    val passphrase: String = "",
    val label: String = "",
    val accountIndexText: String = "0",
    val seedGenerated: Boolean = false,
    val seedAcknowledged: Boolean = false,
    val wordCount: Int = 12,
    val diceText: String = "",
    val useDice: Boolean = false,
    val usePassphrase: Boolean = false,
    val useCustomPath: Boolean = false,
    val customPath: String = "",
) {
    /** Never render seed or passphrase into logs/crash reports. */
    override fun toString(): String = "CosignerSlot(kind=$kind, secrets=[REDACTED])"
}

/** Inputs that drive off-main-thread key derivation, keyed for change detection. */
private data class DeviceInput(
    val walletId: String?,
    val seedText: String,
    val passphrase: String,
    val accountText: String,
    val customPath: String?,
)

/** Deferred result of attaching a signing key from a dialog. */
private data class AttachResult(
    val error: String? = null,
    val slotIndex: Int? = null,
    val seedText: String? = null,
    val passphrase: String? = null,
    val walletId: String? = null,
)

@Composable
fun MultisigWizardScreen(
    mode: MultisigWizardMode,
    availableSignerWallets: List<MultisigSignerWallet>,
    existingWalletNames: List<String>,
    isLoading: Boolean = false,
    error: String? = null,
    onDeriveCosignerKey: (
        walletId: String,
        scriptType: MultisigScriptType,
        account: Int,
        customPath: String?,
    ) -> MultisigWizardSupport.CosignerKey?,
    onCreate: (WalletImportConfig) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val defaultName = stringResource(R.string.multisig_wizard_default_name)
    val scanErrorMessage = stringResource(R.string.multisig_wizard_scan_error)
    val localKeyMismatchMessage = stringResource(R.string.multisig_wizard_local_key_mismatch)
    val seedIncompleteMessage = stringResource(R.string.multisig_wizard_seed_incomplete)
    val seedNotInQuorumMessage = stringResource(R.string.multisig_wizard_seed_not_in_quorum)
    val walletNotInQuorumMessage = stringResource(R.string.multisig_wizard_wallet_not_in_quorum)
    val signerAlreadyAddedMessage = stringResource(R.string.multisig_wizard_signer_already_added)

    var step by remember { mutableStateOf(WizardStep.WALLET) }
    var name by remember { mutableStateOf("") }
    // Importing can involve any existing script type; generating is native SegWit only.
    var scriptType by remember(mode) {
        mutableStateOf(MultisigScriptType.P2WSH)
    }
    var totalText by remember { mutableStateOf("3") }
    val total = totalText.toIntOrNull() ?: 0
    var thresholdText by remember { mutableStateOf("2") }
    // Preserved from a pasted config in import mode. Generating keeps SegWit
    // sorted; Taproot ignores this and stays in cosigner order (multi_a).
    var isSorted by remember(mode) { mutableStateOf(true) }
    var entryMethod by remember(mode) {
        mutableStateOf(if (mode == MultisigWizardMode.IMPORT) EntryMethod.PASTE else EntryMethod.MANUAL)
    }
    var configText by remember { mutableStateOf("") }
    var parsedConfig by remember { mutableStateOf<MultisigWalletConfig?>(null) }
    var slots by remember(mode) { mutableStateOf(defaultSlots(mode)) }
    var expandedSlot by remember { mutableStateOf<Int?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var scanSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showConfigScanner by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var createError by remember { mutableStateOf<String?>(null) }
    var createAttempted by remember { mutableStateOf(false) }
    var descriptorCopied by remember { mutableStateOf(false) }
    var previewAddresses by remember { mutableStateOf(emptyList<String>()) }
    var seedsBackedUp by remember(mode) { mutableStateOf(false) }
    var showAddSeed by remember { mutableStateOf(false) }
    var addSeedText by remember { mutableStateOf("") }
    var addSeedPassphrase by remember { mutableStateOf("") }
    var showAddSeedPassphrase by remember { mutableStateOf(false) }
    var addSeedError by remember { mutableStateOf<String?>(null) }
    var addSeedWorking by remember { mutableStateOf(false) }
    var showAddWallet by remember { mutableStateOf(false) }
    var addWalletId by remember { mutableStateOf<String?>(null) }
    var addWalletError by remember { mutableStateOf<String?>(null) }
    var addWalletWorking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val defaultPath = MultisigWizardSupport.defaultDerivationPath(scriptType)
    val threshold = thresholdText.toIntOrNull() ?: 0
    val effectiveName =
        remember(name, existingWalletNames, defaultName) {
            name.trim().ifBlank { uniqueWalletName(defaultName, existingWalletNames) }
        }
    val configCosignerLines =
        remember(configText, defaultPath) {
            if (configText.isBlank()) {
                emptyList()
            } else {
                MultisigWizardSupport.parseExternalCosigners(configText, defaultPath)
            }
        }

    fun resizeSlots(newTotal: Int) {
        if (mode == MultisigWizardMode.GENERATE) seedsBackedUp = false
        slots =
            when {
                newTotal == slots.size -> slots
                newTotal < slots.size -> slots.take(newTotal)
                else -> slots + List(newTotal - slots.size) {
                    if (mode == MultisigWizardMode.GENERATE) {
                        CosignerSlot(kind = SlotKind.NEW_SIGNER)
                    } else {
                        CosignerSlot(kind = SlotKind.XPUB)
                    }
                }
            }
    }

    fun handleTotalText(value: String) {
        if (value.isNotEmpty() && !value.all(Char::isDigit)) return
        val digits = value.take(2)
        val parsed = digits.toIntOrNull()
        // Enforce the upper bound in the field; lower values stay editable (typing
        // "12" passes through "1") and are flagged by validation.
        totalText =
            if (parsed != null && parsed > MultisigWizardSupport.MAX_COSIGNERS) {
                MultisigWizardSupport.MAX_COSIGNERS.toString()
            } else {
                digits
            }
        val effective = totalText.toIntOrNull()
        if (effective != null &&
            effective in MultisigWizardSupport.MIN_COSIGNERS..MultisigWizardSupport.MAX_COSIGNERS
        ) {
            resizeSlots(effective)
            if (thresholdText.toIntOrNull() ?: 0 !in 1..effective) {
                thresholdText = minOf(2, effective).toString()
            }
        }
    }

    fun handleThresholdText(value: String) {
        if (value.isNotEmpty() && !value.all(Char::isDigit)) return
        val digits = value.take(2)
        val parsed = digits.toIntOrNull()
        val maxAllowed =
            totalText.toIntOrNull()
                ?.takeIf {
                    it in MultisigWizardSupport.MIN_COSIGNERS..MultisigWizardSupport.MAX_COSIGNERS
                }
        // A signature count can never exceed the cosigner count.
        thresholdText =
            if (parsed != null && maxAllowed != null && parsed > maxAllowed) {
                maxAllowed.toString()
            } else {
                digits
            }
    }

    /**
     * Adopt pasted text as the quorum source. A full config fixes the whole
     * policy and every slot's key; anything else leaves manual state alone.
     * Re-pasting an identical config keeps already attached signing keys.
     */
    fun adoptConfigText(
        text: String,
        force: Boolean = false,
    ): MultisigWalletConfig? {
        configText = text
        val parsed = if (text.isBlank()) null else MultisigWalletParser.parse(text.trim())
        val previous = parsedConfig
        parsedConfig = parsed
        if (parsed == null) return null
        scriptType = parsed.scriptType
        isSorted = parsed.isSorted
        totalText = parsed.totalCosigners.toString()
        thresholdText = parsed.threshold.toString()
        if (name.isBlank()) {
            parsed.name?.takeIf { it.isNotBlank() }?.let { name = it }
        }
        val unchangedQuorum =
            !force &&
                previous != null &&
                previous.externalDescriptor == parsed.externalDescriptor &&
                previous.internalDescriptor == parsed.internalDescriptor
        if (unchangedQuorum) return parsed
        slots =
            parsed.cosigners.map { cosigner ->
                CosignerSlot(
                    kind = SlotKind.XPUB,
                    externalText = formatCosignerEntry(cosigner),
                    expected = cosigner,
                )
            }
        return parsed
    }

    fun generateSeedFor(index: Int) {
        val currentSlot = slots.getOrNull(index) ?: return
        val words12 = currentSlot.wordCount == 12
        val wordCount = if (words12) WordCount.WORDS12 else WordCount.WORDS24
        val dice = if (currentSlot.useDice) currentSlot.diceText else ""
        scope.launch {
            val words =
                withContext(Dispatchers.Default) {
                    // Dice is opt-in: entered rolls are dice-only, otherwise the platform CSPRNG.
                    val entropy = Bip39ChecksumHelper.diceEntropyOrNull(dice, if (words12) 12 else 24)
                    if (entropy != null) {
                        Mnemonic.fromEntropy(entropy).use { it.toString() }
                    } else {
                        Mnemonic(wordCount).use { it.toString() }
                    }
                }
            // The slot list may have shrunk or the slot been switched away from
            // a seed source while the seed was being created; never write into
            // a stale slot.
            val current = slots.getOrNull(index) ?: return@launch
            val generating =
                mode == MultisigWizardMode.GENERATE &&
                    (current.kind == SlotKind.DEVICE || current.kind == SlotKind.NEW_SIGNER)
            if (!generating) return@launch
            seedsBackedUp = false
            slots =
                slots.toMutableList().also {
                    it[index] =
                        current.copy(
                            seedText = words,
                            passphrase = "",
                            seedGenerated = true,
                            seedAcknowledged = false,
                        )
                }
        }
    }

    // Derive device cosigner keys off the main thread. Only complete seeds are
    // attempted so typing does not run PBKDF2 per keystroke.
    val derivedKeys = remember { mutableStateMapOf<Int, MultisigWizardSupport.CosignerKey?>() }
    // Inputs that the last completed derivation used, so a card never validates
    // against a key that is still being derived.
    val derivedInputs = remember { mutableStateMapOf<Int, DeviceInput>() }
    // Only the inputs that affect derivation key the effect, so typing in an
    // unrelated field never re-reads a wallet's mnemonic or reruns PBKDF2.
    val deviceInputs =
        slots.map { slot ->
            when {
                mode == MultisigWizardMode.GENERATE &&
                    (slot.kind == SlotKind.DEVICE || slot.kind == SlotKind.NEW_SIGNER) ->
                    DeviceInput(
                        walletId = null,
                        seedText = slot.seedText,
                        passphrase = if (slot.usePassphrase) slot.passphrase else "",
                        accountText = slot.accountIndexText,
                        customPath = if (slot.useCustomPath) slot.customPath else null,
                    )
                mode == MultisigWizardMode.IMPORT && slot.kind == SlotKind.SEED ->
                    DeviceInput(
                        walletId = null,
                        seedText = slot.seedText,
                        passphrase = slot.passphrase,
                        accountText = slot.accountIndexText,
                        customPath = slot.expected?.let { MultisigWizardSupport.normalizePath(it.derivationPath) },
                    )
                mode == MultisigWizardMode.IMPORT && slot.kind == SlotKind.WALLET ->
                    DeviceInput(
                        walletId = slot.walletId,
                        seedText = "",
                        passphrase = "",
                        accountText = slot.accountIndexText,
                        customPath = slot.expected?.let { MultisigWizardSupport.normalizePath(it.derivationPath) },
                    )
                else -> null
            }
        }
    LaunchedEffect(deviceInputs, scriptType) {
        // Drop the previous results first so a Create tap during the re-derive
        // cannot build a Taproot policy from a stale SegWit-path key.
        derivedKeys.clear()
        derivedInputs.clear()
        val derived =
            withContext(Dispatchers.Default) {
                deviceInputs.mapIndexedNotNull { index, input ->
                    if (input == null) return@mapIndexedNotNull null
                    val account = input.accountText.toIntOrNull()
                    val key =
                        when {
                            account == null && input.customPath == null -> null
                            input.walletId != null ->
                                onDeriveCosignerKey(
                                    input.walletId,
                                    scriptType,
                                    account ?: 0,
                                    input.customPath,
                                )
                            seedWordCount(input.seedText) in VALID_SEED_WORD_COUNTS ->
                                MultisigWizardSupport.keyFromMnemonic(
                                    mnemonic = input.seedText,
                                    passphrase = input.passphrase,
                                    scriptType = scriptType,
                                    account = account ?: 0,
                                    customPath = input.customPath,
                                )
                            else -> null
                        }
                    index to key
                }.toMap()
            }
        // LaunchedEffect cancels the previous run when its keys change, so a stale
        // derivation can never overwrite a newer one past this point.
        derivedKeys.putAll(derived)
        // Record which input produced each result so cards can tell "still deriving"
        // apart from "derived and invalid" and avoid a red validation flash.
        derivedInputs.clear()
        deviceInputs.forEachIndexed { index, input ->
            if (input != null) derivedInputs[index] = input
        }
    }

    fun cosignerFor(index: Int): MultisigCosigner? {
        val slot = slots.getOrNull(index) ?: return null
        return when (slot.kind) {
            SlotKind.XPUB ->
                MultisigWizardSupport.parseExternalCosigners(slot.externalText, defaultPath).firstOrNull()
            SlotKind.SEED, SlotKind.WALLET -> {
                val key = derivedKeys[index] ?: return null
                val expected = slot.expected
                if (expected == null || MultisigWizardSupport.matchesCosigner(key, expected)) {
                    key.toCosigner(slot.label.trim().ifBlank { null })
                } else {
                    null
                }
            }
            SlotKind.DEVICE, SlotKind.NEW_SIGNER ->
                derivedKeys[index]?.toCosigner(slot.label.trim().ifBlank { null })
        }
    }

    val slotCosigners = slots.indices.map { cosignerFor(it) }
    val resolvedCount = slotCosigners.count { it != null }
    val quorumConfig =
        if (threshold in 1..total && resolvedCount == slots.size) {
            MultisigWizardSupport.buildConfig(
                name = effectiveName,
                threshold = threshold,
                scriptType = scriptType,
                cosigners = slotCosigners.filterNotNull(),
                sorted = mode == MultisigWizardMode.GENERATE || isSorted,
            )
        } else {
            null
        }
    val warnings =
        MultisigWizardSupport.quorumWarnings(
            slotCosigners.filterNotNull(),
            scriptType,
        )
    // Every seed/wallet key that actually belongs to this quorum signs here.
    val localKeys: List<MultisigWizardSupport.CosignerKey> =
        if (mode == MultisigWizardMode.IMPORT) {
            slots.mapIndexedNotNull { index, slot ->
                if (slot.kind != SlotKind.SEED && slot.kind != SlotKind.WALLET) return@mapIndexedNotNull null
                val key = derivedKeys[index] ?: return@mapIndexedNotNull null
                val expected = slot.expected
                if (expected == null || MultisigWizardSupport.matchesCosigner(key, expected)) key else null
            }.distinctBy { it.xpub }
        } else {
            val deviceIndex = slots.indexOfFirst { it.kind == SlotKind.DEVICE }
            if (deviceIndex >= 0) listOfNotNull(derivedKeys[deviceIndex]) else emptyList()
        }
    val localMaterial =
        if (quorumConfig != null && localKeys.isNotEmpty()) {
            MultisigWizardSupport.buildLocalCosignerMaterial(quorumConfig, localKeys)
        } else {
            null
        }
    val exportText =
        quorumConfig?.let { MultisigWizardSupport.exportMultipathDescriptor(it) }.orEmpty()

    var previewFailed by remember { mutableStateOf(false) }
    LaunchedEffect(quorumConfig) {
        // Clear first so a previous quorum's addresses are never shown for a new one.
        previewAddresses = emptyList()
        previewFailed = false
        if (quorumConfig != null) {
            previewAddresses =
                withContext(Dispatchers.Default) {
                    MultisigWizardSupport.deriveAddressPreview(quorumConfig, ADDRESS_PREVIEW_COUNT)
                }
            previewFailed = previewAddresses.isEmpty()
        }
    }
    // Creation requires BDK to have accepted the descriptor and derived the
    // addresses the user is asked to verify on their signing devices.
    val addressPreviewReady = previewAddresses.size == ADDRESS_PREVIEW_COUNT + 1

    val hasSeedInput = slots.any { it.seedText.isNotBlank() }
    val anyGeneratedSeed = slots.any { it.seedText.isNotBlank() }
    val generatedSeedNeedsBackup =
        mode == MultisigWizardMode.GENERATE && anyGeneratedSeed && !seedsBackedUp

    fun requestBack() {
        when {
            step == WizardStep.REVIEW -> step = WizardStep.KEYS
            step == WizardStep.KEYS -> step = WizardStep.WALLET
            hasSeedInput -> showDiscardDialog = true
            else -> onBack()
        }
    }

    BackHandler(enabled = step != WizardStep.WALLET || hasSeedInput) {
        requestBack()
    }

    fun applyCosigners(text: String, fromIndex: Int): Int {
        val parsed = MultisigWizardSupport.parseExternalCosigners(text, defaultPath)
        if (parsed.isEmpty()) return 0
        // A full existing config carries its own policy. Adopting only the keys would
        // silently rebuild a different wallet (wrong script type, threshold, or size).
        if (mode == MultisigWizardMode.IMPORT) {
            MultisigWalletParser.parse(text)?.let { imported ->
                adoptConfigText(text)
                entryMethod = EntryMethod.PASTE
                return imported.cosigners.size
            }
        }
        val updated = slots.toMutableList()
        var cursor = fromIndex
        var applied = 0
        for (cosigner in parsed) {
            while (cursor < updated.size && updated[cursor].kind != SlotKind.XPUB) cursor += 1
            if (cursor >= updated.size) break
            updated[cursor] =
                updated[cursor].copy(
                    kind = SlotKind.XPUB,
                    externalText = formatCosignerEntry(cosigner),
                )
            cursor += 1
            applied += 1
        }
        if (applied > 0) {
            slots = updated
            scanError = null
        }
        return applied
    }

    /**
     * Route raw cosigner-card input to the right slot kind: multi-word alphabetic
     * text is a seed phrase, anything else is an xpub. Editing an xpub keeps the
     * manual row unconstrained; a seed still has to match a pasted config cosigner.
     */
    fun onManualKeyInput(index: Int, text: String) {
        val slot = slots.getOrNull(index) ?: return
        val seedLike = looksLikeSeedText(text)
        slots =
            slots.toMutableList().also {
                it[index] =
                    if (seedLike) {
                        slot.copy(
                            kind = SlotKind.SEED,
                            seedText = text,
                            externalText = "",
                            walletId = null,
                        )
                    } else {
                        slot.copy(
                            kind = SlotKind.XPUB,
                            externalText = text,
                            seedText = "",
                            passphrase = "",
                            expected = null,
                            walletId = null,
                        )
                    }
            }
    }

    /** Multi-line cosigner xpubs spread across rows; a seed or bad key stays in the field. */
    fun onManualPaste(index: Int, text: String) {
        if (looksLikeSeedText(text)) {
            onManualKeyInput(index, text.trim())
            return
        }
        if (applyCosigners(text, index) == 0) {
            onManualKeyInput(index, text.trim())
        }
    }

    /**
     * Match a pasted seed to the cosigner it belongs to by deriving at each
     * expected path and comparing xpubs; assign it to that slot on success.
     * Heavy work runs off the main thread, the slot write happens on main.
     */
    fun attachSeed() {
        if (addSeedWorking || addSeedText.isBlank()) return
        val seedInput = addSeedText
        val passphraseInput = addSeedPassphrase.takeIf { it.isNotBlank() }
        val slotsSnapshot = slots
        val derivedSnapshot = derivedKeys.toMap()
        addSeedWorking = true
        addSeedError = null
        scope.launch {
            val result =
                withContext(Dispatchers.Default) {
                    val words = MultisigWizardSupport.normalizeMnemonicInput(seedInput)
                    if (words.split(' ').count { it.isNotBlank() } !in VALID_SEED_WORD_COUNTS) {
                        return@withContext AttachResult(error = seedIncompleteMessage)
                    }
                    val match =
                        slotsSnapshot.withIndex().firstNotNullOfOrNull { (index, slot) ->
                            val expected = slot.expected ?: return@firstNotNullOfOrNull null
                            MultisigWizardSupport.keyFromMnemonic(
                                mnemonic = seedInput,
                                passphrase = passphraseInput,
                                scriptType = scriptType,
                                customPath = expected.derivationPath,
                            )?.takeIf { MultisigWizardSupport.matchesCosigner(it, expected) }
                                ?.let { index to it }
                        } ?: return@withContext AttachResult(error = seedNotInQuorumMessage)
                    val (index, key) = match
                    val slot = slotsSnapshot.getOrNull(index)
                        ?: return@withContext AttachResult(error = seedNotInQuorumMessage)
                    when {
                        slot.kind == SlotKind.SEED &&
                            MultisigWizardSupport.normalizeMnemonicInput(slot.seedText) == words ->
                            AttachResult(error = signerAlreadyAddedMessage)
                        slot.kind == SlotKind.WALLET && slot.walletId != null &&
                            derivedSnapshot[index]?.xpub == key.xpub ->
                            AttachResult(error = signerAlreadyAddedMessage)
                        slot.kind != SlotKind.XPUB ->
                            AttachResult(error = signerAlreadyAddedMessage)
                        else ->
                            AttachResult(
                                slotIndex = index,
                                seedText = words,
                                passphrase = passphraseInput,
                            )
                    }
                }
            addSeedWorking = false
            applyAttachResult(
                result,
                onAttached = {
                    showAddSeed = false
                    addSeedText = ""
                    addSeedPassphrase = ""
                    addSeedError = null
                },
                onError = { addSeedError = it },
            ) { index, seedText, passphrase, walletId ->
                slots =
                    slots.toMutableList().also {
                        it[index] =
                            it[index].copy(
                                kind = if (walletId != null) SlotKind.WALLET else SlotKind.SEED,
                                seedText = seedText,
                                passphrase = passphrase,
                                walletId = walletId,
                            )
                    }
            }
        }
    }

    /** Match an existing seed wallet's key to its cosigner, then assign it. */
    fun attachWallet(walletId: String) {
        if (addWalletWorking) return
        val slotsSnapshot = slots
        val derivedSnapshot = derivedKeys.toMap()
        addWalletWorking = true
        addWalletError = null
        scope.launch {
            val result =
                withContext(Dispatchers.Default) {
                    val match =
                        slotsSnapshot.withIndex().firstNotNullOfOrNull { (index, slot) ->
                            val expected = slot.expected ?: return@firstNotNullOfOrNull null
                            val customPath =
                                MultisigWizardSupport.normalizePath(expected.derivationPath)
                            onDeriveCosignerKey(walletId, scriptType, 0, customPath)
                                ?.takeIf { MultisigWizardSupport.matchesCosigner(it, expected) }
                                ?.let { index to it }
                        } ?: return@withContext AttachResult(error = walletNotInQuorumMessage)
                    val (index, key) = match
                    val slot = slotsSnapshot.getOrNull(index)
                        ?: return@withContext AttachResult(error = walletNotInQuorumMessage)
                    when {
                        slot.kind == SlotKind.WALLET && slot.walletId == walletId ->
                            AttachResult(error = signerAlreadyAddedMessage)
                        slot.kind == SlotKind.SEED && slot.seedText.isNotBlank() &&
                            derivedSnapshot[index]?.xpub == key.xpub ->
                            AttachResult(error = signerAlreadyAddedMessage)
                        slot.kind != SlotKind.XPUB ->
                            AttachResult(error = signerAlreadyAddedMessage)
                        else -> AttachResult(slotIndex = index, walletId = walletId)
                    }
                }
            addWalletWorking = false
            applyAttachResult(
                result,
                onAttached = {
                    showAddWallet = false
                    addWalletId = null
                    addWalletError = null
                },
                onError = { addWalletError = it },
            ) { index, seedText, passphrase, walletId ->
                slots =
                    slots.toMutableList().also {
                        it[index] =
                            it[index].copy(
                                kind = if (walletId != null) SlotKind.WALLET else SlotKind.SEED,
                                seedText = seedText,
                                passphrase = passphrase,
                                walletId = walletId,
                            )
                    }
            }
        }
    }

    fun removeSigningKey(index: Int) {
        val slot = slots.getOrNull(index) ?: return
        if (slot.kind != SlotKind.SEED && slot.kind != SlotKind.WALLET) return
        slots =
            slots.toMutableList().also {
                it[index] =
                    slot.copy(
                        kind = SlotKind.XPUB,
                        seedText = "",
                        passphrase = "",
                        walletId = null,
                    )
            }
    }

    fun onEntryMethodChange(method: EntryMethod) {
        if (method == entryMethod) return
        entryMethod = method
        when (method) {
            EntryMethod.PASTE -> {
                // The pasted config defines the whole quorum; re-adopt so manual
                // edits never leak into a config-driven wallet.
                adoptConfigText(configText, force = true)
            }
            EntryMethod.MANUAL -> {
                // Carry bare cosigner key lines from the paste field into the
                // manual rows so the detected-keys hint is actionable.
                if (parsedConfig == null && configCosignerLines.isNotEmpty()) {
                    if (configCosignerLines.size in MultisigWizardSupport.MIN_COSIGNERS..
                        MultisigWizardSupport.MAX_COSIGNERS
                    ) {
                        totalText = configCosignerLines.size.toString()
                        resizeSlots(configCosignerLines.size)
                        if (thresholdText.toIntOrNull() ?: 0 !in 1..configCosignerLines.size) {
                            thresholdText = minOf(2, configCosignerLines.size).toString()
                        }
                    }
                    val updated = slots.toMutableList()
                    configCosignerLines.forEachIndexed { index, cosigner ->
                        val slot = updated.getOrNull(index) ?: return@forEachIndexed
                        if (slot.expected == null && slot.kind == SlotKind.XPUB && slot.externalText.isBlank()) {
                            updated[index] = slot.copy(externalText = formatCosignerEntry(cosigner))
                        }
                    }
                    slots = updated
                }
            }
        }
    }

    if (showConfigScanner) {
        ImportQrScannerDialog(
            sequentialScan = false,
            scanError = scanError,
            onCodeScanned = { scanned ->
                if (adoptConfigText(scanned) != null) {
                    showConfigScanner = false
                } else {
                    scanError = scanErrorMessage
                }
            },
            onDismiss = {
                showConfigScanner = false
                scanError = null
            },
        )
    }

    if (scanSlotIndex != null) {
        ImportQrScannerDialog(
            sequentialScan = false,
            scanError = scanError,
            onCodeScanned = { scanned ->
                val index = scanSlotIndex ?: 0
                if (looksLikeSeedText(scanned)) {
                    onManualKeyInput(index, scanned.trim())
                    scanSlotIndex = null
                    scanError = null
                } else {
                    val applied = applyCosigners(scanned, index)
                    if (applied == 0) {
                        scanError = scanErrorMessage
                    } else {
                        scanSlotIndex = null
                    }
                }
            },
            onDismiss = {
                scanSlotIndex = null
                scanError = null
            },
        )
    }

    if (showAddSeed) {
        AddSeedDialog(
            seedText = addSeedText,
            onSeedTextChange = {
                addSeedText = it
                addSeedError = null
            },
            passphrase = addSeedPassphrase,
            onPassphraseChange = { addSeedPassphrase = it },
            showPassphrase = showAddSeedPassphrase,
            onShowPassphraseChange = { showAddSeedPassphrase = it },
            error = addSeedError,
            working = addSeedWorking,
            onConfirm = { attachSeed() },
            onDismiss = {
                showAddSeed = false
                addSeedError = null
            },
        )
    }

    if (showAddWallet) {
        AddWalletDialog(
            wallets = availableSignerWallets,
            selectedWalletId = addWalletId,
            onSelect = {
                addWalletId = it
                addWalletError = null
            },
            error = addWalletError,
            working = addWalletWorking,
            onConfirm = { addWalletId?.let { attachWallet(it) } },
            onDismiss = {
                showAddWallet = false
                addWalletError = null
            },
        )
    }

    if (showDiscardDialog) {
        IbisConfirmDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = stringResource(R.string.multisig_wizard_discard_title),
            message = stringResource(R.string.multisig_wizard_discard_message),
            confirmText = stringResource(R.string.multisig_wizard_discard_confirm),
            onConfirm = {
                slots = defaultSlots(mode)
                showDiscardDialog = false
                onBack()
            },
            dismissText = stringResource(R.string.loc_51bac044),
        )
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::requestBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.loc_cdfc6e09),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text =
                    stringResource(
                        if (mode == MultisigWizardMode.IMPORT) {
                            R.string.multisig_import_title
                        } else {
                            R.string.multisig_wizard_title
                        },
                    ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        WizardStepIndicator(step = step)
        Spacer(modifier = Modifier.height(12.dp))

        when (step) {
            WizardStep.WALLET -> {
                WalletNameCard(
                    name = name,
                    onNameChange = { name = it },
                    namePlaceholder = effectiveName,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (mode == MultisigWizardMode.IMPORT) {
                    EntryMethodCard(
                        entryMethod = entryMethod,
                        onEntryMethodChange = ::onEntryMethodChange,
                        configText = configText,
                        onConfigTextChange = { adoptConfigText(it) },
                        parsedConfig = parsedConfig,
                        cosignerLineCount = configCosignerLines.size,
                        onScanConfig = {
                            scanError = null
                            showConfigScanner = true
                        },
                    )
                    if (entryMethod == EntryMethod.MANUAL) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PolicyFields(
                            mode = mode,
                            scriptType = scriptType,
                            onScriptTypeChange = { scriptType = it },
                            totalText = totalText,
                            onTotalTextChange = ::handleTotalText,
                            thresholdText = thresholdText,
                            onThresholdChange = ::handleThresholdText,
                            thresholdValid = threshold in 1..total,
                        )
                    }
                } else {
                    PolicyFields(
                        mode = mode,
                        scriptType = scriptType,
                        onScriptTypeChange = { scriptType = it },
                        totalText = totalText,
                        onTotalTextChange = ::handleTotalText,
                        thresholdText = thresholdText,
                        onThresholdChange = ::handleThresholdText,
                        thresholdValid = threshold in 1..total,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val canContinue =
                    if (mode == MultisigWizardMode.IMPORT && entryMethod == EntryMethod.PASTE) {
                        parsedConfig != null
                    } else {
                        threshold in 1..total &&
                            total in MultisigWizardSupport.MIN_COSIGNERS..MultisigWizardSupport.MAX_COSIGNERS &&
                            effectiveName.isNotBlank()
                    }
                IbisButton(
                    onClick = { step = WizardStep.KEYS },
                    enabled = canContinue,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.welcome_continue))
                }
            }

            WizardStep.KEYS -> {
                KeysSummaryCard(
                    policyLabel =
                        quorumConfig?.policyLabel
                            ?: "$threshold-of-$total ${scriptType.displayName}",
                    addedCount = resolvedCount,
                    totalCount = slots.size,
                    heldCount = localKeys.size,
                    required = threshold.coerceAtLeast(1),
                    showAddActions = mode == MultisigWizardMode.IMPORT && entryMethod == EntryMethod.PASTE,
                    walletsAvailable = availableSignerWallets.isNotEmpty(),
                    onAddSeed = {
                        addSeedText = ""
                        addSeedPassphrase = ""
                        addSeedError = null
                        showAddSeed = true
                    },
                    onAddWallet = {
                        addWalletId = null
                        addWalletError = null
                        showAddWallet = true
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (mode == MultisigWizardMode.GENERATE) {
                    slots.forEachIndexed { index, slot ->
                        GenerateCosignerCard(
                            index = index,
                            slot = slot,
                            fingerprint = derivedKeys[index]?.fingerprint,
                            defaultPath = defaultPath,
                            onGenerate = { generateSeedFor(index) },
                            onSlotChange = { updated ->
                                slots = slots.toMutableList().also { it[index] = updated }
                                seedsBackedUp = false
                            },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                } else if (entryMethod == EntryMethod.PASTE) {
                    slots.forEachIndexed { index, slot ->
                        PasteCosignerRow(
                            index = index,
                            slot = slot,
                            derivedKey = derivedKeys[index],
                            walletName = availableSignerWallets.firstOrNull { it.id == slot.walletId }?.name,
                            expanded = expandedSlot == index,
                            onExpandedChange = { expand ->
                                expandedSlot = if (expand) index else if (expandedSlot == index) null else expandedSlot
                            },
                            onRemoveSigningKey = { removeSigningKey(index) },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                } else {
                    slots.forEachIndexed { index, slot ->
                        ManualCosignerCard(
                            index = index,
                            slot = slot,
                            scriptType = scriptType,
                            availableSignerWallets = availableSignerWallets,
                            derivedKey = derivedKeys[index],
                            derivationPending =
                                deviceInputs.getOrNull(index)?.let { derivedInputs[index] != it } ?: false,
                            onKeyInput = { text -> onManualKeyInput(index, text) },
                            onSlotChange = { updated ->
                                slots = slots.toMutableList().also { it[index] = updated }
                            },
                            onScan = {
                                scanError = null
                                scanSlotIndex = index
                            },
                            onPaste = { text -> onManualPaste(index, text) },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                warnings.forEach { warning ->
                    val message =
                        when (warning) {
                            MultisigWizardSupport.QuorumWarning.DUPLICATE_FINGERPRINT ->
                                stringResource(R.string.multisig_wizard_duplicate_fingerprint)
                            MultisigWizardSupport.QuorumWarning.PATH_MISMATCH ->
                                stringResource(R.string.multisig_wizard_path_mismatch)
                        }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                if (quorumConfig == null && resolvedCount == slots.size) {
                    Text(
                        text = stringResource(R.string.multisig_wizard_quorum_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                if (mode == MultisigWizardMode.GENERATE && anyGeneratedSeed) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SeedsBackedUpCard(
                        checked = seedsBackedUp,
                        onCheckedChange = { seedsBackedUp = it },
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                IbisButton(
                    onClick = { step = WizardStep.REVIEW },
                    enabled = quorumConfig != null && !generatedSeedNeedsBackup,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.dust_alert_review))
                }
            }

            WizardStep.REVIEW -> {
                val config = quorumConfig
                if (config == null) {
                    Text(
                        text = stringResource(R.string.multisig_wizard_quorum_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                } else {
                    ReviewStep(
                        config = config,
                        previewAddresses = previewAddresses,
                        exportText = exportText,
                        localKeys = localKeys,
                        descriptorCopied = descriptorCopied,
                        onCopyDescriptor = {
                            SecureClipboard.copyAndScheduleClear(context, exportText)
                            descriptorCopied = true
                        },
                    )
                }

                if (quorumConfig != null && !addressPreviewReady && previewAddresses.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    if (previewFailed) {
                        // BDK rejected the descriptor: creation is blocked, so say why.
                        Text(
                            text = stringResource(R.string.multisig_wizard_preview_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed,
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = BitcoinOrange,
                            strokeWidth = 2.dp,
                        )
                    }
                }

                // Only surface repository errors from an attempt made in this screen;
                // shared UI state can still hold an error from a previous screen.
                (createError ?: error.takeIf { createAttempted })?.let { message ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                IbisButton(
                    onClick = {
                        if (isLoading) return@IbisButton
                        createError = null
                        val config = quorumConfig ?: return@IbisButton
                        val localMaterialValue =
                            if (localKeys.isNotEmpty()) {
                                MultisigWizardSupport.buildLocalCosignerMaterial(config, localKeys)
                            } else {
                                null
                            }
                        if (localKeys.isNotEmpty() && localMaterialValue == null) {
                            createError = localKeyMismatchMessage
                            return@IbisButton
                        }
                        createAttempted = true
                        onCreate(
                            WalletImportConfig(
                                name = effectiveName,
                                keyMaterial = config.externalDescriptor,
                                addressType =
                                    when (config.scriptType) {
                                        MultisigScriptType.P2TR -> AddressType.TAPROOT
                                        MultisigScriptType.P2SH -> AddressType.LEGACY
                                        else -> AddressType.SEGWIT
                                    },
                                network = WalletNetwork.BITCOIN,
                                isWatchOnly = localKeys.isEmpty(),
                                masterFingerprint = config.cosigners.firstOrNull()?.fingerprint,
                                gapLimit = StoredWallet.DEFAULT_GAP_LIMIT,
                                multisigConfig = config,
                                localCosignerKeyMaterial = localMaterialValue,
                            ),
                        )
                    },
                    enabled = quorumConfig != null && !isLoading && addressPreviewReady &&
                        (localKeys.isEmpty() || localMaterial != null) && !generatedSeedNeedsBackup,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = BitcoinOrange,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text(stringResource(R.string.multisig_wizard_create))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

/** Applies an [AttachResult] produced off the main thread; the slot write stays on main. */
private fun applyAttachResult(
    result: AttachResult,
    onAttached: () -> Unit,
    onError: (String) -> Unit,
    assign: (index: Int, seedText: String, passphrase: String, walletId: String?) -> Unit,
) {
    val error = result.error
    val index = result.slotIndex
    when {
        error != null -> onError(error)
        index != null -> {
            assign(index, result.seedText.orEmpty(), result.passphrase.orEmpty(), result.walletId)
            onAttached()
        }
        else -> onAttached()
    }
}

private fun defaultSlots(mode: MultisigWizardMode): List<CosignerSlot> =
    if (mode == MultisigWizardMode.GENERATE) {
        List(3) { CosignerSlot(kind = SlotKind.NEW_SIGNER) }.toMutableList().also {
            it[0] = it[0].copy(kind = SlotKind.DEVICE)
        }
    } else {
        List(3) { CosignerSlot(kind = SlotKind.XPUB) }
    }

@Composable
private fun WizardStepIndicator(step: WizardStep) {
    val labels =
        listOf(
            stringResource(R.string.multisig_wizard_step_wallet),
            stringResource(R.string.multisig_wizard_step_keys),
            stringResource(R.string.multisig_wizard_step_review),
        )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        labels.forEachIndexed { index, _ ->
            val active = index <= step.ordinal
            Surface(
                modifier = Modifier.weight(1f).height(4.dp),
                color = if (active) BitcoinOrange else DarkSurfaceVariant,
                shape = RoundedCornerShape(2.dp),
            ) {}
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = labels.getOrElse(step.ordinal) { labels.first() },
        style = MaterialTheme.typography.bodySmall,
        color = BitcoinOrange,
    )
}

@Composable
private fun WalletNameCard(
    name: String,
    onNameChange: (String) -> Unit,
    namePlaceholder: String,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.multisig_wizard_name_label),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            IbisTextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        namePlaceholder,
                        color = TextSecondary.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(8.dp),
                colors = wizardFieldColors(),
            )
        }
    }
}

@Composable
private fun EntryMethodCard(
    entryMethod: EntryMethod,
    onEntryMethodChange: (EntryMethod) -> Unit,
    configText: String,
    onConfigTextChange: (String) -> Unit,
    parsedConfig: MultisigWalletConfig?,
    cosignerLineCount: Int,
    onScanConfig: () -> Unit,
) {
    val context = LocalContext.current
    val mainActivity = context as? MainActivity
    val scope = rememberCoroutineScope()
    val readErrorMessage = stringResource(R.string.multisig_wizard_file_read_failed)
    // File import for descriptor/BSMS/Caravan/keystore exports. Read off the main
    // thread and hand the text to the same path as a paste so validation stays in
    // one place.
    val configFilePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val text =
                        withContext(Dispatchers.IO) {
                            runCatching {
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    stream.readBytesWithLimit(InputLimits.BACKUP_FILE_BYTES)
                                        .toString(Charsets.UTF_8)
                                }.orEmpty()
                            }.getOrNull()
                        }
                    if (text.isNullOrBlank()) {
                        Toast.makeText(context, readErrorMessage, Toast.LENGTH_SHORT).show()
                    } else {
                        onConfigTextChange(text.trim())
                    }
                }
            }
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.multisig_wizard_entry_method),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WizardChoiceButton(
                    label = stringResource(R.string.multisig_wizard_entry_paste),
                    selected = entryMethod == EntryMethod.PASTE,
                    onClick = { onEntryMethodChange(EntryMethod.PASTE) },
                    modifier = Modifier.weight(1f),
                )
                WizardChoiceButton(
                    label = stringResource(R.string.multisig_wizard_entry_manual),
                    selected = entryMethod == EntryMethod.MANUAL,
                    onClick = { onEntryMethodChange(EntryMethod.MANUAL) },
                    modifier = Modifier.weight(1f),
                )
            }

            if (entryMethod == EntryMethod.PASTE) {
                Spacer(modifier = Modifier.height(12.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    IbisTextField(
                        value = configText,
                        onValueChange = onConfigTextChange,
                        modifier = Modifier.fillMaxWidth(),
                        title = stringResource(R.string.multisig_wizard_config_label),
                        placeholder = {
                            Text(
                                stringResource(R.string.multisig_wizard_config_hint),
                                color = TextSecondary.copy(alpha = 0.5f),
                            )
                        },
                        minLines = 3,
                        shape = RoundedCornerShape(8.dp),
                        colors = wizardFieldColors(),
                    )
                    ScanPasteIcons(
                        onScan = onScanConfig,
                        onPaste = onConfigTextChange,
                        tint = BitcoinOrange,
                        scanContentDescription = stringResource(R.string.multisig_wizard_scan_config),
                        onImportFile = {
                            mainActivity?.skipNextBackgroundLockForActivityResult()
                            configFilePicker.launch(arrayOf("application/json", "text/*", "*/*"))
                        },
                        importFileContentDescription =
                            stringResource(R.string.multisig_wizard_import_file),
                        modifier = Modifier.align(Alignment.BottomEnd).fieldCornerInset(),
                    )
                }
                // Dynamic status only. The area stays empty until the user types,
                // pastes, scans or imports, so no static helper text competes with
                // the feedback.
                if (configText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val parsed = parsedConfig
                    when {
                        parsed != null -> {
                            val cosignersText =
                                pluralStringResource(
                                    R.plurals.multisig_wizard_config_cosigners,
                                    parsed.totalCosigners,
                                    parsed.totalCosigners,
                                )
                            Text(
                                text = "${parsed.policyLabel} · $cosignersText",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                            )
                        }
                        // Must precede the cosigner-lines hint: a sortedmulti_a
                        // config still yields cosigner lines, so its unsupported
                        // warning would otherwise never show.
                        MultisigWizardSupport.looksLikeSortedMultiA(configText) ->
                            Text(
                                text = stringResource(R.string.multisig_wizard_config_sortedmulti_a),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                        cosignerLineCount > 0 ->
                            Text(
                                text = stringResource(R.string.multisig_wizard_config_lines_detected),
                                style = MaterialTheme.typography.bodySmall,
                                color = BitcoinOrange,
                            )
                        else ->
                            Text(
                                text = stringResource(R.string.multisig_wizard_config_invalid),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyFields(
    mode: MultisigWizardMode,
    scriptType: MultisigScriptType,
    onScriptTypeChange: (MultisigScriptType) -> Unit,
    totalText: String,
    onTotalTextChange: (String) -> Unit,
    thresholdText: String,
    onThresholdChange: (String) -> Unit,
    thresholdValid: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.multisig_wizard_script_type),
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            // Generating offers the two modern vault types; importing must also
            // reach the nested and legacy types an existing quorum may use.
            val scriptOptions =
                if (mode == MultisigWizardMode.GENERATE) {
                    listOf(MultisigScriptType.P2WSH, MultisigScriptType.P2TR)
                } else {
                    listOf(
                        MultisigScriptType.P2SH,
                        MultisigScriptType.P2SH_P2WSH,
                        MultisigScriptType.P2WSH,
                        MultisigScriptType.P2TR,
                    )
                }
            ScriptTypeDropdown(
                options =
                    scriptOptions.map { type ->
                        ScriptTypeOption(
                            value = type,
                            title = "${type.titleForSelector()} - ${type.displayName}",
                            subtitle = type.descriptionForSelector(),
                        )
                    },
                selected = scriptType,
                onSelect = onScriptTypeChange,
                modifier = Modifier.fillMaxWidth(),
            )
            if (mode == MultisigWizardMode.GENERATE && scriptType == MultisigScriptType.P2TR) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.multisig_wizard_taproot_not_musig),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.multisig_wizard_threshold),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    IbisTextField(
                        value = thresholdText,
                        onValueChange = onThresholdChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !thresholdValid,
                        shape = RoundedCornerShape(8.dp),
                        colors = wizardFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.multisig_wizard_total),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    IbisTextField(
                        value = totalText,
                        onValueChange = onTotalTextChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = totalText.toIntOrNull()?.let {
                            it !in MultisigWizardSupport.MIN_COSIGNERS..MultisigWizardSupport.MAX_COSIGNERS
                        } != false,
                        shape = RoundedCornerShape(8.dp),
                        colors = wizardFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun KeysSummaryCard(
    policyLabel: String,
    addedCount: Int,
    totalCount: Int,
    heldCount: Int,
    required: Int,
    showAddActions: Boolean,
    walletsAvailable: Boolean,
    onAddSeed: () -> Unit,
    onAddWallet: () -> Unit,
) {
    // The quorum is the blocking metric: every cosigner key must be present to
    // continue. Only once it is complete does signing capability become the
    // relevant count, so the header never shows two competing "x of y" values.
    val quorumComplete = totalCount > 0 && addedCount >= totalCount
    val signingComplete = heldCount >= required
    val fraction =
        if (quorumComplete) {
            if (required > 0) (heldCount.toFloat() / required).coerceIn(0f, 1f) else 0f
        } else {
            if (totalCount > 0) (addedCount.toFloat() / totalCount).coerceIn(0f, 1f) else 0f
        }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = policyLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text =
                    if (quorumComplete) {
                        stringResource(R.string.multisig_wizard_signing_count_format, heldCount, required)
                    } else {
                        stringResource(
                            R.string.multisig_wizard_cosigner_keys_count_format,
                            addedCount,
                            totalCount,
                        )
                    },
                style = MaterialTheme.typography.bodyMedium,
                color =
                    when {
                        !quorumComplete -> BitcoinOrange
                        signingComplete -> SuccessGreen
                        heldCount > 0 -> BitcoinOrange
                        else -> TextSecondary
                    },
            )
            if (quorumComplete) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text =
                        stringResource(
                            R.string.multisig_wizard_cosigner_keys_count_format,
                            addedCount,
                            totalCount,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = SuccessGreen,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(DarkSurfaceVariant),
            ) {
                if (fraction > 0f) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction)
                                .background(
                                    if (quorumComplete && signingComplete) SuccessGreen else BitcoinOrange,
                                ),
                    )
                }
            }
            if (showAddActions) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IbisButton(
                        onClick = onAddSeed,
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    ) {
                        Text(stringResource(R.string.multisig_wizard_add_seed))
                    }
                    IbisButton(
                        onClick = onAddWallet,
                        enabled = walletsAvailable,
                        modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                    ) {
                        Text(stringResource(R.string.multisig_wizard_add_wallet))
                    }
                }
                if (!walletsAvailable) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.multisig_wizard_no_signer_wallets),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

/** Compact status chip for a cosigner row: signs here or watch-only. */
@Composable
private fun StatusChip(
    text: String,
    active: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (active) SuccessGreen.copy(alpha = 0.15f) else DarkSurfaceVariant,
        border = BorderStroke(1.dp, if (active) SuccessGreen else BorderColor),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) SuccessGreen else TextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

/** Read-only cosigner row for a quorum loaded from a pasted config. */
@Composable
private fun PasteCosignerRow(
    index: Int,
    slot: CosignerSlot,
    derivedKey: MultisigWizardSupport.CosignerKey?,
    walletName: String?,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onRemoveSigningKey: () -> Unit,
) {
    val context = LocalContext.current
    var xpubCopied by remember { mutableStateOf(false) }
    val isSigner = slot.kind != SlotKind.XPUB && derivedKey != null
    val identity = slot.expected ?: derivedKey?.toCosigner()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onExpandedChange(!expanded) }
                        .padding(IbisSpacing.RowStandard),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.multisig_wizard_cosigner_format, index + 1),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    identity?.let { cosigner ->
                        Text(
                            text =
                                "${cosigner.fingerprint} · m/" +
                                    cosigner.derivationPath.removePrefix("m/"),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusChip(
                    text =
                        stringResource(
                            if (isSigner) {
                                R.string.multisig_wizard_signer
                            } else {
                                R.string.multisig_wizard_watch_only
                            },
                        ),
                    active = isSigner,
                )
                Icon(
                    imageVector =
                        if (expanded) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                    contentDescription =
                        if (expanded) {
                            stringResource(R.string.loc_729b34d2)
                        } else {
                            stringResource(R.string.loc_b47e7391)
                        },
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
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                ) {
                    identity?.xpub?.let { xpub ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkBackground),
                            border = BorderStroke(1.dp, BorderColor),
                        ) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(IbisSpacing.RowStandard),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = xpub,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier =
                                        Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable {
                                                SecureClipboard.copyAndScheduleClear(context, xpub)
                                                xpubCopied = true
                                            },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription =
                                            if (xpubCopied) {
                                                stringResource(R.string.loc_5d00536d)
                                            } else {
                                                stringResource(R.string.loc_fceb7ead)
                                            },
                                        tint = if (xpubCopied) SuccessGreen else TextSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    when {
                        slot.kind == SlotKind.XPUB ->
                            Text(
                                text = stringResource(R.string.multisig_wizard_no_signing_key),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        derivedKey == null ->
                            Text(
                                text = stringResource(R.string.multisig_wizard_seed_incomplete),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                        else -> {
                            Text(
                                text =
                                    if (slot.kind == SlotKind.SEED) {
                                        stringResource(R.string.multisig_wizard_signing_key_seed)
                                    } else {
                                        stringResource(
                                            R.string.multisig_wizard_signing_key_wallet_format,
                                            walletName ?: "",
                                        )
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                                color = SuccessGreen,
                            )
                            TextButton(onClick = onRemoveSigningKey) {
                                Text(
                                    text = stringResource(R.string.multisig_wizard_remove_signing_key),
                                    color = ErrorRed,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Editable cosigner card for a manually built quorum. One key field takes either
 * a cosigner xpub or a BIP39 seed phrase; the input type is detected from the
 * text, so there is no source selector. A seed reveals the passphrase (and
 * account) fields and signs on this device; an xpub stays watch-only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualCosignerCard(
    index: Int,
    slot: CosignerSlot,
    scriptType: MultisigScriptType,
    availableSignerWallets: List<MultisigSignerWallet>,
    derivedKey: MultisigWizardSupport.CosignerKey?,
    derivationPending: Boolean,
    onKeyInput: (String) -> Unit,
    onSlotChange: (CosignerSlot) -> Unit,
    onScan: () -> Unit,
    onPaste: (String) -> Unit,
) {
    val defaultPath = MultisigWizardSupport.defaultDerivationPath(scriptType)
    var showPassphrase by remember { mutableStateOf(false) }
    var showWalletMenu by remember { mutableStateOf(false) }
    val seedMode = slot.kind == SlotKind.SEED
    val keyText = if (seedMode) slot.seedText else slot.externalText
    val parsedXpub =
        if (seedMode) {
            null
        } else {
            MultisigWizardSupport.parseExternalCosigners(slot.externalText, defaultPath).firstOrNull()
        }
    val seedComplete = seedMode && seedWordCount(slot.seedText) in VALID_SEED_WORD_COUNTS
    val seedPending = seedMode && derivationPending
    val keyInvalid =
        keyText.isNotBlank() && !seedPending &&
            if (seedMode) {
                seedComplete && derivedKey == null
            } else {
                parsedXpub == null
            }
    // Never paint the error state on a transient frame: keep it hidden until the
    // input has been stable and still invalid for a moment. A valid paste lands
    // inside this window, so the border only ever turns from neutral to green.
    var showError by remember { mutableStateOf(false) }
    LaunchedEffect(keyText, seedMode, scriptType, derivedKey, seedPending) {
        showError = false
        if (keyInvalid) {
            delay(KEY_ERROR_DEBOUNCE_MS)
            showError = true
        }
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
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.multisig_wizard_cosigner_format, index + 1),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (availableSignerWallets.isNotEmpty()) {
                    val selectedWallet = availableSignerWallets.firstOrNull { it.id == slot.walletId }
                    ExposedDropdownMenuBox(
                        expanded = showWalletMenu,
                        onExpandedChange = { showWalletMenu = it },
                    ) {
                        CompactDropdownField(
                            value =
                                selectedWallet?.name
                                    ?: stringResource(R.string.multisig_wizard_local_signer),
                            expanded = showWalletMenu,
                            dense = true,
                            modifier =
                                Modifier
                                    .widthIn(max = 168.dp)
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = showWalletMenu,
                            onDismissRequest = { showWalletMenu = false },
                            modifier =
                                Modifier
                                    .exposedDropdownSize(true)
                                    .background(DarkSurface),
                        ) {
                            IbisDropdownMenuItem(
                                text = {
                                    DropdownOptionText(
                                        title = stringResource(R.string.multisig_wizard_wallet_none),
                                        subtitle = "",
                                        selected = slot.kind != SlotKind.WALLET,
                                    )
                                },
                                onClick = {
                                    showWalletMenu = false
                                    if (slot.kind == SlotKind.WALLET) {
                                        onSlotChange(slot.toKind(SlotKind.XPUB))
                                    }
                                },
                                leadingIcon = {
                                    if (slot.kind != SlotKind.WALLET) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = stringResource(R.string.common_selected),
                                            tint = BitcoinOrange,
                                        )
                                    }
                                },
                            )
                            availableSignerWallets.forEach { wallet ->
                                val selected = slot.kind == SlotKind.WALLET && wallet.id == slot.walletId
                                IbisDropdownMenuItem(
                                    text = {
                                        DropdownOptionText(
                                            title = wallet.name,
                                            subtitle = "",
                                            selected = selected,
                                        )
                                    },
                                    onClick = {
                                        showWalletMenu = false
                                        onSlotChange(
                                            slot.copy(
                                                kind = SlotKind.WALLET,
                                                walletId = wallet.id,
                                                seedText = "",
                                                passphrase = "",
                                                externalText = "",
                                            ),
                                        )
                                    },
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
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            when (slot.kind) {
                SlotKind.WALLET -> {
                    // The wallet is chosen from the header dropdown; the body only
                    // reports whether its key could be derived for this cosigner.
                    Spacer(modifier = Modifier.height(6.dp))
                    when {
                        derivedKey != null ->
                            Text(
                                text =
                                    stringResource(
                                        R.string.multisig_wizard_device_key_format,
                                        derivedKey.fingerprint,
                                        derivedKey.derivationPath,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                            )
                        derivationPending -> Unit
                        else ->
                            Text(
                                text = stringResource(R.string.multisig_wizard_wallet_key_unavailable),
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed,
                            )
                    }
                }

                else -> {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        SensitiveSeedIme {
                            IbisTextField(
                                value = keyText,
                                onValueChange = onKeyInput,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = {
                                    Text(
                                        stringResource(R.string.multisig_wizard_key_or_seed_hint),
                                        color = TextSecondary.copy(alpha = 0.5f),
                                    )
                                },
                                minLines = 3,
                                isError = showError && keyInvalid,
                                keyboardOptions =
                                    if (seedMode) sensitiveSeedKeyboardOptions() else KeyboardOptions.Default,
                                shape = RoundedCornerShape(8.dp),
                                colors = wizardFieldColors(),
                            )
                        }
                        ScanPasteIcons(
                            onScan = onScan,
                            onPaste = onPaste,
                            tint = BitcoinOrange,
                            scanContentDescription = stringResource(R.string.multisig_wizard_scan_cosigner),
                            modifier = Modifier.align(Alignment.BottomEnd).fieldCornerInset(),
                        )
                    }

                    if (seedMode) {
                        Spacer(modifier = Modifier.height(8.dp))
                        IbisTextField(
                            value = slot.passphrase,
                            onValueChange = { onSlotChange(slot.copy(passphrase = it)) },
                            modifier = Modifier.fillMaxWidth(),
                            title = stringResource(R.string.multisig_wizard_passphrase_label),
                            singleLine = true,
                            visualTransformation =
                                if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                FieldIconButton(onClick = { showPassphrase = !showPassphrase }) {
                                    Icon(
                                        imageVector =
                                            if (showPassphrase) {
                                                Icons.Default.VisibilityOff
                                            } else {
                                                Icons.Default.Visibility
                                            },
                                        contentDescription = null,
                                        tint = TextSecondary,
                                    )
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = wizardFieldColors(),
                        )
                        if (slot.expected == null) {
                            AccountField(slot = slot, onSlotChange = onSlotChange)
                        }
                    }

                    if (keyText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        when {
                            seedMode && derivedKey != null ->
                                Text(
                                    text =
                                        stringResource(
                                            R.string.multisig_wizard_device_key_format,
                                            derivedKey.fingerprint,
                                            derivedKey.derivationPath,
                                        ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                )
                            seedPending -> Unit
                            seedMode && seedComplete && showError ->
                                Text(
                                    text = stringResource(R.string.multisig_wizard_seed_invalid),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                )
                            seedMode && seedComplete -> Unit
                            seedMode ->
                                Text(
                                    text = stringResource(R.string.multisig_wizard_seed_incomplete),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                )
                            parsedXpub != null ->
                                Text(
                                    text =
                                        "${parsedXpub.fingerprint} · m/" +
                                            parsedXpub.derivationPath.removePrefix("m/"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SuccessGreen,
                                )
                            showError ->
                                Text(
                                    text = stringResource(R.string.multisig_wizard_xpub_origin_required),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorRed,
                                )
                            else -> Unit
                        }
                    }
                }
            }
        }
    }
}

/** Account index field; hidden when a pasted config fixes the cosigner's path. */
@Composable
private fun AccountField(
    slot: CosignerSlot,
    onSlotChange: (CosignerSlot) -> Unit,
) {
    Spacer(modifier = Modifier.height(8.dp))
    IbisTextField(
        value = slot.accountIndexText,
        onValueChange = { value ->
            val accepted =
                value.isEmpty() ||
                    (
                        value.all(Char::isDigit) &&
                            (value.toIntOrNull() ?: Int.MAX_VALUE) <=
                                MultisigWizardSupport.MAX_COSIGNER_ACCOUNT
                    )
            if (accepted) onSlotChange(slot.copy(accountIndexText = value.take(3)))
        },
        isError = slot.accountIndexText.toIntOrNull() == null,
        title = stringResource(R.string.multisig_wizard_account_index),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(8.dp),
        colors = wizardFieldColors(),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AddSeedDialog(
    seedText: String,
    onSeedTextChange: (String) -> Unit,
    passphrase: String,
    onPassphraseChange: (String) -> Unit,
    showPassphrase: Boolean,
    onShowPassphraseChange: (Boolean) -> Unit,
    error: String?,
    working: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    IbisConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.multisig_wizard_add_seed_title),
        message = stringResource(R.string.multisig_wizard_add_seed_help),
        confirmText = stringResource(R.string.multisig_wizard_add_action),
        onConfirm = onConfirm,
        confirmEnabled = !working && seedText.isNotBlank(),
        dismissText = stringResource(R.string.loc_51bac044),
        body = {
            SensitiveSeedIme {
                IbisTextField(
                    value = seedText,
                    onValueChange = onSeedTextChange,
                    modifier = Modifier.fillMaxWidth(),
                    title = stringResource(R.string.multisig_wizard_seed_label),
                    minLines = 2,
                    isError = error != null,
                    keyboardOptions = sensitiveSeedKeyboardOptions(),
                    shape = RoundedCornerShape(8.dp),
                    colors = wizardFieldColors(),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            IbisTextField(
                value = passphrase,
                onValueChange = onPassphraseChange,
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.loc_d271ea89),
                singleLine = true,
                visualTransformation =
                    if (showPassphrase) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    FieldIconButton(onClick = { onShowPassphraseChange(!showPassphrase) }) {
                        Icon(
                            imageVector =
                                if (showPassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = TextSecondary,
                        )
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = wizardFieldColors(),
            )
            if (error != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }
            if (working) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = BitcoinOrange,
                    strokeWidth = 2.dp,
                )
            }
        },
    )
}

@Composable
private fun AddWalletDialog(
    wallets: List<MultisigSignerWallet>,
    selectedWalletId: String?,
    onSelect: (String) -> Unit,
    error: String?,
    working: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    IbisConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.multisig_wizard_add_wallet_title),
        message = stringResource(R.string.multisig_wizard_add_wallet_help),
        confirmText = stringResource(R.string.multisig_wizard_add_action),
        onConfirm = onConfirm,
        confirmEnabled = !working && selectedWalletId != null,
        dismissText = stringResource(R.string.loc_51bac044),
        body = {
            if (wallets.isEmpty()) {
                Text(
                    text = stringResource(R.string.multisig_wizard_no_signer_wallets),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            } else {
                wallets.forEach { wallet ->
                    val selected = wallet.id == selectedWalletId
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelect(wallet.id) }
                                .padding(IbisSpacing.RowStandard),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = wallet.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = stringResource(R.string.common_selected),
                                tint = BitcoinOrange,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            if (error != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }
            if (working) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = BitcoinOrange,
                    strokeWidth = 2.dp,
                )
            }
        },
    )
}

@Composable
private fun SeedsBackedUpCard(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (checked) {
                        SuccessGreen.copy(alpha = 0.12f)
                    } else {
                        BitcoinOrange.copy(alpha = 0.12f)
                    },
            ),
        border = BorderStroke(1.dp, if (checked) SuccessGreen else BitcoinOrange),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCheckedChange(!checked) }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors =
                    CheckboxDefaults.colors(
                        checkedColor = BitcoinOrange,
                        uncheckedColor = TextSecondary,
                    ),
            )
            Text(
                text = stringResource(R.string.multisig_wizard_backed_up_all),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/**
 * GENERATE-mode cosigner card. DEVICE is the cosigner this phone signs with;
 * NEW_SIGNER seeds are displayed once for backup and then discarded.
 */
@Composable
private fun GenerateCosignerCard(
    index: Int,
    slot: CosignerSlot,
    fingerprint: String?,
    defaultPath: String,
    onGenerate: () -> Unit,
    onSlotChange: (CosignerSlot) -> Unit,
) {
    var showAdvanced by remember { mutableStateOf(false) }
    var showPassphrase by remember { mutableStateOf(false) }
    val customPathInvalid =
        slot.customPath.isNotBlank() && !MultisigWizardSupport.isValidOriginPath(slot.customPath)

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
                text = stringResource(R.string.multisig_wizard_cosigner_format, index + 1),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            when (slot.kind) {
                SlotKind.DEVICE -> {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.multisig_wizard_this_device),
                        style = MaterialTheme.typography.bodySmall,
                        color = SuccessGreen,
                    )
                }
                else -> Unit
            }
            Spacer(modifier = Modifier.height(12.dp))
            GeneratedSeedSection(
                slot = slot,
                wordCount = slot.wordCount,
                fingerprint = fingerprint,
                onWordCountChange = { count ->
                    // Changing length starts a fresh seed, as in single-sig generation.
                    onSlotChange(
                        slot.copy(
                            wordCount = count,
                            seedText = "",
                            seedGenerated = false,
                            seedAcknowledged = false,
                        ),
                    )
                },
                onGenerate = onGenerate,
                onSlotChange = onSlotChange,
                advancedOptions = {
                    ExpandableSectionHeader(
                        text = stringResource(R.string.loc_20a1d916),
                        expanded = showAdvanced,
                        onClick = { showAdvanced = !showAdvanced },
                        content = {
                            AnimatedVisibility(
                                visible = showAdvanced,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                Column {
                                    // Dice rolls are opt-in entropy for the generated seed.
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onSlotChange(slot.copy(useDice = !slot.useDice)) },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = slot.useDice,
                                            onCheckedChange = { onSlotChange(slot.copy(useDice = it)) },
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
                                        visible = slot.useDice,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column {
                                            val minDiceRolls =
                                                remember(slot.wordCount) {
                                                    Bip39ChecksumHelper.minGenerateDiceRolls(slot.wordCount)
                                                }
                                            val diceValid =
                                                slot.diceText.isBlank() ||
                                                    Bip39ChecksumHelper.isValidDiceRolls(slot.diceText, minDiceRolls)
                                            Text(
                                                text =
                                                    pluralStringResource(
                                                        R.plurals.loc_8f1d6a33,
                                                        minDiceRolls,
                                                        minDiceRolls,
                                                    ),
                                                color = TextSecondary,
                                                modifier = Modifier.padding(start = 12.dp),
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            IbisTextField(
                                                value = slot.diceText,
                                                onValueChange = { value ->
                                                    onSlotChange(slot.copy(diceText = value.filter { it in '0'..'9' }))
                                                },
                                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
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
                                                colors = wizardFieldColors(),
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
                                                    color = ErrorRed,
                                                    modifier = Modifier.padding(start = 12.dp),
                                                    style = MaterialTheme.typography.bodySmall,
                                                )
                                            }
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
                                                    onSlotChange(slot.copy(usePassphrase = !slot.usePassphrase))
                                                },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = slot.usePassphrase,
                                            onCheckedChange = { onSlotChange(slot.copy(usePassphrase = it)) },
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
                                        visible = slot.usePassphrase,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        IbisTextField(
                                            value = slot.passphrase,
                                            onValueChange = { onSlotChange(slot.copy(passphrase = it)) },
                                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 8.dp),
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
                                                                Icons.Default.VisibilityOff
                                                            } else {
                                                                Icons.Default.Visibility
                                                            },
                                                        contentDescription = null,
                                                        tint = TextSecondary,
                                                    )
                                                }
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            colors = wizardFieldColors(),
                                        )
                                    }

                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    onSlotChange(slot.copy(useCustomPath = !slot.useCustomPath))
                                                },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = slot.useCustomPath,
                                            onCheckedChange = { onSlotChange(slot.copy(useCustomPath = it)) },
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
                                        visible = slot.useCustomPath,
                                        enter = expandVertically(),
                                        exit = shrinkVertically(),
                                    ) {
                                        Column {
                                            IbisTextField(
                                                value = slot.customPath,
                                                onValueChange = { onSlotChange(slot.copy(customPath = it)) },
                                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                                                placeholder = {
                                                    Text(
                                                        defaultPath,
                                                        color = TextSecondary.copy(alpha = 0.5f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                },
                                                singleLine = true,
                                                isError = customPathInvalid,
                                                shape = RoundedCornerShape(8.dp),
                                                colors = wizardFieldColors(),
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                    }
                                }
                            }
                        },
                    )
                },
            )
        }
    }
}

/**
 * Switching sources drops every secret the previous source held (typed seed,
 * passphrase, wallet selection) so a seed can never silently follow a slot
 * into a source that would discard or persist it differently.
 */
private fun CosignerSlot.toKind(newKind: SlotKind): CosignerSlot =
    if (newKind == kind) {
        this
    } else {
        copy(
            kind = newKind,
            walletId = null,
            seedText = "",
            passphrase = "",
            seedGenerated = false,
            seedAcknowledged = false,
            diceText = "",
            useDice = false,
        )
    }

@Composable
private fun ReviewStep(
    config: github.aeonbtc.ibiswallet.data.model.MultisigWalletConfig,
    previewAddresses: List<String>,
    exportText: String,
    localKeys: List<MultisigWizardSupport.CosignerKey>,
    descriptorCopied: Boolean,
    onCopyDescriptor: () -> Unit,
) {
    val context = LocalContext.current
    val mainActivity = context as? MainActivity
    val savedMessage = stringResource(R.string.multisig_wizard_file_saved)
    val saveFailedMessage = stringResource(R.string.multisig_wizard_file_save_failed)
    val bsmsText =
        remember(config, previewAddresses) {
            MultisigWizardSupport.exportBsms(config, previewAddresses.firstOrNull())
        }
    val caravanText = remember(config) { MultisigWizardSupport.exportCaravanJson(config) }
    var showDescriptor by remember { mutableStateOf(false) }
    var showDescriptorQr by remember { mutableStateOf(false) }
    var showAddresses by remember { mutableStateOf(false) }
    var showCosigners by remember { mutableStateOf(false) }
    val localFingerprints = localKeys.map { it.fingerprint.lowercase() }.toSet()

    fun writeTo(
        uri: Uri?,
        text: String?,
    ) {
        if (uri == null || text == null) return
        val ok =
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    ?: error("no stream")
            }.isSuccess
        Toast.makeText(context, if (ok) savedMessage else saveFailedMessage, Toast.LENGTH_SHORT).show()
    }

    val saveBsmsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            writeTo(uri, bsmsText)
        }
    val saveCaravanLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            writeTo(uri, caravanText)
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.multisig_wizard_signing_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (localKeys.isEmpty()) {
                Text(
                    text = stringResource(R.string.multisig_wizard_review_no_keys),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.multisig_wizard_review_no_keys_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            } else {
                Text(
                    text = stringResource(R.string.multisig_wizard_review_local_keys_format, localKeys.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                ReviewSubcard(
                    label = null,
                    value = localKeys.joinToString(" · ") { it.fingerprint },
                    valueStyle = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text =
                        stringResource(
                            R.string.multisig_wizard_review_requirement_format,
                            config.threshold,
                            config.totalCosigners,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (localKeys.size >= config.threshold) {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.multisig_wizard_review_local_ready,
                                localKeys.size,
                                localKeys.size,
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SuccessGreen,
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
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = stringResource(R.string.multisig_wizard_review_policy),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Policy details live in their own bordered subcard so the title reads
            // as a section heading, like Cosigners / Addresses / Descriptor.
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = DarkBackground),
                border = BorderStroke(1.dp, BorderColor),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(IbisSpacing.RowStandard),
                ) {
                    Text(
                        text = config.scriptType.shortDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text =
                            "${config.policyLabel} · " +
                                pluralStringResource(
                                    R.plurals.multisig_wizard_policy_detail,
                                    config.totalCosigners,
                                    config.threshold,
                                    config.totalCosigners,
                                ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    if (!config.isSorted && config.scriptType != MultisigScriptType.P2TR) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.multisig_wizard_unsorted_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = BitcoinOrange,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showCosigners = !showCosigners }
                        .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.multisig_wizard_review_cosigners),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Icon(
                    imageVector =
                        if (showCosigners) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                    contentDescription =
                        if (showCosigners) {
                            stringResource(R.string.loc_729b34d2)
                        } else {
                            stringResource(R.string.loc_b47e7391)
                        },
                    tint = TextSecondary,
                )
            }
            if (showCosigners) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    config.cosigners.forEachIndexed { index, cosigner ->
                        val isLocal = cosigner.fingerprint.lowercase() in localFingerprints
                        val role =
                            if (isLocal) stringResource(R.string.multisig_wizard_this_device) else ""
                        val label =
                            stringResource(R.string.multisig_wizard_cosigner_format, index + 1) +
                                if (role.isNotBlank()) " · $role" else ""
                        ReviewSubcard(
                            label = label,
                            value = "${cosigner.fingerprint} · m/${cosigner.derivationPath.removePrefix("m/")}",
                            valueStyle = MaterialTheme.typography.bodySmall,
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
                        .clickable { showAddresses = !showAddresses }
                        .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.multisig_wizard_review_addresses),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Icon(
                    imageVector =
                        if (showAddresses) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                    contentDescription =
                        if (showAddresses) {
                            stringResource(R.string.loc_729b34d2)
                        } else {
                            stringResource(R.string.loc_b47e7391)
                        },
                    tint = TextSecondary,
                )
            }
            if (showAddresses) {
                Spacer(modifier = Modifier.height(2.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    previewAddresses.forEachIndexed { index, address ->
                        val label =
                            if (index == previewAddresses.lastIndex) {
                                stringResource(R.string.multisig_wizard_change_address)
                            } else {
                                stringResource(R.string.multisig_wizard_receive_address_format, index + 1)
                            }
                        ReviewSubcard(
                            label = label,
                            value = address,
                            valueStyle = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.multisig_wizard_verify_addresses),
                    style = MaterialTheme.typography.bodySmall,
                    color = BitcoinOrange,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDescriptor = !showDescriptor }
                        .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.multisig_wizard_descriptor),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onCopyDescriptor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription =
                            if (descriptorCopied) {
                                stringResource(R.string.loc_5d00536d)
                            } else {
                                stringResource(R.string.loc_fceb7ead)
                            },
                        tint = if (descriptorCopied) SuccessGreen else TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { showDescriptorQr = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = stringResource(R.string.descriptor_qr_content_description),
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Icon(
                    imageVector =
                        if (showDescriptor) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                    contentDescription =
                        if (showDescriptor) {
                            stringResource(R.string.loc_729b34d2)
                        } else {
                            stringResource(R.string.loc_b47e7391)
                        },
                    tint = TextSecondary,
                )
            }
            if (showDescriptor) {
                Spacer(modifier = Modifier.height(4.dp))
                ReviewSubcard(
                    label = null,
                    value = exportText,
                    valueStyle = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = BorderColor)
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IbisButton(
                    onClick = {
                        mainActivity?.skipNextBackgroundLockForActivityResult()
                        saveBsmsLauncher.launch("${fileSafeName(config.name)}.bsms")
                    },
                    enabled = bsmsText != null,
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                ) {
                    Text(stringResource(R.string.multisig_wizard_save_bsms))
                }
                IbisButton(
                    onClick = {
                        mainActivity?.skipNextBackgroundLockForActivityResult()
                        saveCaravanLauncher.launch("${fileSafeName(config.name)}.caravan.json")
                    },
                    enabled = caravanText != null,
                    modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                ) {
                    Text(stringResource(R.string.multisig_wizard_save_caravan))
                }
            }
            if (config.scriptType == MultisigScriptType.P2TR) {
                // The BSMS record carries the descriptor, so a Taproot-aware signer
                // can read it. Caravan only builds sortedmulti, hence disabled.
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.multisig_wizard_taproot_export_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            } else {
                if (bsmsText == null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.multisig_wizard_bsms_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                if (caravanText == null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.multisig_wizard_caravan_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }
    }

    if (showDescriptorQr) {
        TextQrDialog(
            title = stringResource(R.string.multisig_wizard_descriptor),
            content = exportText,
            contentDescription = stringResource(R.string.descriptor_qr_content_description),
            onDismiss = { showDescriptorQr = false },
        )
    }
}

@Composable
private fun MultisigScriptType.titleForSelector(): String =
    when (this) {
        MultisigScriptType.P2SH -> AddressType.LEGACY.titleText()
        MultisigScriptType.P2SH_P2WSH -> AddressType.NESTED_SEGWIT.titleText()
        MultisigScriptType.P2WSH -> AddressType.SEGWIT.titleText()
        MultisigScriptType.P2TR -> AddressType.TAPROOT.titleText()
    }

@Composable
private fun MultisigScriptType.descriptionForSelector(): String =
    when (this) {
        MultisigScriptType.P2SH -> stringResource(R.string.multisig_wizard_script_legacy_short_desc)
        MultisigScriptType.P2SH_P2WSH -> stringResource(R.string.multisig_wizard_script_p2sh_desc)
        MultisigScriptType.P2WSH -> stringResource(R.string.multisig_wizard_script_p2wsh_desc)
        MultisigScriptType.P2TR -> stringResource(R.string.multisig_wizard_script_p2tr_desc)
    }

/** Bordered subcard used for every reviewed value (policy, cosigners, addresses, descriptor). */
@Composable
private fun ReviewSubcard(
    label: String?,
    value: String,
    valueStyle: TextStyle,
    monospace: Boolean = true,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = DarkBackground),
        border = BorderStroke(1.dp, BorderColor),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(IbisSpacing.RowStandard),
        ) {
            if (!label.isNullOrBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = value,
                style = valueStyle,
                fontFamily = if (monospace) FontFamily.Monospace else null,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun WizardChoiceButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    subLabel: String? = null,
) {
    val background =
        when {
            !enabled -> DarkSurfaceVariant.copy(alpha = 0.4f)
            selected -> BitcoinOrange.copy(alpha = 0.18f)
            else -> DarkSurfaceVariant
        }
    val content =
        when {
            !enabled -> TextSecondary.copy(alpha = 0.3f)
            selected -> MaterialTheme.colorScheme.onBackground
            else -> TextSecondary
        }
    Surface(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        modifier = modifier.height(if (subLabel == null) 44.dp else 56.dp),
        shape = RoundedCornerShape(8.dp),
        color = background,
        border = BorderStroke(1.dp, if (!enabled) BorderColor.copy(alpha = 0.35f) else if (selected) BitcoinOrange else BorderColor),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = content.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun wizardFieldColors() =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = BitcoinOrange,
        unfocusedBorderColor = BorderColor,
        focusedTextColor = MaterialTheme.colorScheme.onBackground,
        unfocusedTextColor = MaterialTheme.colorScheme.onBackground,
        cursorColor = BitcoinOrange,
    )

/** Filesystem-safe base name for exported quorum files. */
private fun fileSafeName(name: String?): String =
    (name ?: "multisig").trim().replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(48).ifBlank { "multisig" }

private fun formatCosignerEntry(cosigner: MultisigCosigner): String {
    val path = cosigner.derivationPath.removePrefix("m/").removePrefix("/")
    return "[${cosigner.fingerprint}/$path]${cosigner.xpub}"
}

private fun seedWordCount(text: String): Int =
    text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

/**
 * True when [text] is a multi-word alphabetic phrase, i.e. a seed being typed or
 * pasted rather than an xpub (which is one alphanumeric token).
 */
private fun looksLikeSeedText(text: String): Boolean {
    val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return words.size >= 2 && words.all { word -> word.all(Char::isLetter) }
}

private val VALID_SEED_WORD_COUNTS = setOf(12, 15, 18, 21, 24)

/** How long an invalid key must stay invalid before the red error state is painted. */
private const val KEY_ERROR_DEBOUNCE_MS = 350L

/** Receive addresses previewed in review; one change address follows them. */
private const val ADDRESS_PREVIEW_COUNT = 2

private fun uniqueWalletName(
    base: String,
    existing: List<String>,
): String {
    val count = existing.count { name -> name == base || name.matches(Regex("${Regex.escape(base)}_(\\d+)")) }
    return if (count == 0) base else "${base}_${count + 1}"
}

/**
 * Generate-and-back-up UI for GENERATE-mode cosigners.
 * The seed is displayed once; nothing here persists it.
 */
@Composable
private fun GeneratedSeedSection(
    slot: CosignerSlot,
    wordCount: Int,
    fingerprint: String? = null,
    onWordCountChange: (Int) -> Unit,
    onGenerate: () -> Unit,
    onSlotChange: (CosignerSlot) -> Unit,
    advancedOptions: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var seedCopied by remember(slot.seedText) { mutableStateOf(false) }
    var showSeedQr by remember(slot.seedText) { mutableStateOf(false) }
    val minDiceRolls = remember(wordCount) { Bip39ChecksumHelper.minGenerateDiceRolls(wordCount) }
    val diceValid =
        !slot.useDice ||
            slot.diceText.isBlank() ||
            Bip39ChecksumHelper.isValidDiceRolls(slot.diceText, minDiceRolls)

    // Per-cosigner length, kept visible so Regenerate can change it later.
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WizardChoiceButton(
            label = stringResource(R.string.loc_a34ad456),
            selected = wordCount == 12,
            onClick = { onWordCountChange(12) },
            modifier = Modifier.weight(1f),
        )
        WizardChoiceButton(
            label = stringResource(R.string.loc_4e15e68f),
            selected = wordCount == 24,
            onClick = { onWordCountChange(24) },
            modifier = Modifier.weight(1f),
        )
    }

    // Dice / passphrase / derivation options sit above the generate action so they are set
    // before the seed exists, matching the single-sig generate screen. The header brings its own
    // 12dp of top spacing.
    advancedOptions()

    // 8dp above the divider matches the 8dp the header leaves above the Advanced box; the
    // generate action keeps its 12dp row spacing below the line.
    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = BorderColor)
    Spacer(modifier = Modifier.height(12.dp))

    if (slot.seedText.isBlank()) {
        IbisButton(
            onClick = onGenerate,
            enabled = diceValid,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        ) {
            Text(stringResource(R.string.multisig_wizard_generate_action))
        }
        return
    }

    val words =
        remember(slot.seedText) {
            slot.seedText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkBackground),
        border = BorderStroke(1.dp, BorderColor),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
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
                fingerprint?.let { fp ->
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
                        SecureClipboard.copyAndScheduleClear(context, slot.seedText)
                        seedCopied = true
                    },
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, BorderColor),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription =
                                if (seedCopied) {
                                    stringResource(R.string.loc_5d00536d)
                                } else {
                                    stringResource(R.string.loc_fceb7ead)
                                },
                            tint = if (seedCopied) SuccessGreen else TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    OutlinedIconButton(
                        onClick = onGenerate,
                        enabled = diceValid,
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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

    if (showSeedQr) {
        SeedQrDialog(seed = slot.seedText, onDismiss = { showSeedQr = false })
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
                        SeedWordItem(index = rightIndex + 1, word = words[rightIndex])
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
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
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
