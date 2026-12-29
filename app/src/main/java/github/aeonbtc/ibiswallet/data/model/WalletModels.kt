package github.aeonbtc.ibiswallet.data.model

/**
 * Seed phrase format used to derive the wallet.
 * Determines key stretching algorithm and derivation paths.
 */
enum class SeedFormat {
    /** Standard BIP39 mnemonic - PBKDF2 with "mnemonic" salt, BIP44/84/86 paths */
    BIP39,
    /** Electrum v2+ Standard - PBKDF2 with "electrum" salt, P2PKH at m/ */
    ELECTRUM_STANDARD,
    /** Electrum v2+ Segwit - PBKDF2 with "electrum" salt, P2WPKH at m/0'/ */
    ELECTRUM_SEGWIT,
}

/**
 * Address type for the wallet (determines derivation path and address format)
 */
enum class AddressType(
    val displayName: String,
    // Protocol token shown as subtext; stays English in every locale.
    val scriptName: String,
    val description: String,
    val defaultPath: String,
    val accountPath: String, // Account-level derivation path without m/ prefix (for descriptor origin)
) {
    LEGACY(
        displayName = "Legacy",
        scriptName = "P2PKH",
        description = "P2PKH - Legacy addresses start with '1'",
        defaultPath = "m/44'/0'/0'/0",
        accountPath = "44'/0'/0'",
    ),
    /**
     * Nested SegWit (P2SH-P2WPKH, BIP49). Import/edit-only - the create-wallet
     * flow must never offer this type - it exists so existing nested vaults can
     * be recovered, re-derived, or migrated from Wallet Settings.
     */
    NESTED_SEGWIT(
        displayName = "Nested SegWit",
        scriptName = "P2SH-P2WPKH",
        description = "P2SH-P2WPKH - Nested SegWit addresses start with '3'",
        defaultPath = "m/49'/0'/0'/0",
        accountPath = "49'/0'/0'",
    ),
    SEGWIT(
        displayName = "SegWit",
        scriptName = "P2WPKH",
        description = "P2WPKH - Native SegWit addresses start with 'bc1q'",
        defaultPath = "m/84'/0'/0'/0",
        accountPath = "84'/0'/0'",
    ),
    TAPROOT(
        displayName = "Taproot",
        scriptName = "P2TR",
        description = "P2TR - Taproot addresses start with 'bc1p'",
        defaultPath = "m/86'/0'/0'/0",
        accountPath = "86'/0'/0'",
    ),
}

enum class WalletPolicyType {
    SINGLE_SIG,
    MULTISIG,
}

/** The backend that owns a wallet entry. */
enum class WalletKind {
    BITCOIN,
    LIQUID_WATCH_ONLY,
    LIGHTNING_NODE,
}

enum class MultisigScriptType(
    val displayName: String,
    // Protocol/format labels stay English in every locale (AGENTS.md untranslatable terms).
    val shortDescription: String,
) {
    P2WSH("P2WSH", "Native SegWit"),
    P2SH_P2WSH("P2SH-P2WSH", "Nested SegWit"),

    /** Legacy P2SH multisig (`sh(multi(...))`), import-only. */
    P2SH("P2SH", "Legacy P2SH"),

    /**
     * Tapscript M-of-N (`tr(NUMS,multi_a(...))`). Single script leaf and a
     * provably unspendable internal key, so the quorum is the only spend path.
     * Keys stay in cosigner order - `sortedmulti_a` is not supported by the
     * pinned Miniscript parser, and sorting xpubs is not equivalent.
     */
    P2TR("P2TR", "Tapscript M-of-N"),
}

data class MultisigCosigner(
    val fingerprint: String,
    val derivationPath: String,
    val xpub: String,
    val label: String? = null,
)

data class MultisigWalletConfig(
    val name: String? = null,
    val threshold: Int,
    val totalCosigners: Int,
    val scriptType: MultisigScriptType = MultisigScriptType.P2WSH,
    val isSorted: Boolean = true,
    val externalDescriptor: String,
    val internalDescriptor: String,
    val cosigners: List<MultisigCosigner> = emptyList(),
    val sourceFormat: String? = null,
) {
    val policyLabel: String
        get() = "$threshold-of-$totalCosigners ${scriptType.displayName}"
}

enum class PsbtSessionStatus {
    IN_PROGRESS,
    READY_TO_BROADCAST,
    BROADCAST,
}

data class PsbtSigningSession(
    val id: String,
    val walletId: String,
    val originalPsbtBase64: String,
    val workingPsbtBase64: String,
    val signerExportPsbtBase64: String,
    val requiredSignatures: Int,
    val presentSignatures: Int = 0,
    val importedPartials: List<String> = emptyList(),
    val pendingLabel: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val status: PsbtSessionStatus = PsbtSessionStatus.IN_PROGRESS,
)

/**
 * Stored wallet metadata
 */
data class StoredWallet(
    val id: String,
    val name: String,
    val addressType: AddressType,
    val derivationPath: String,
    val isWatchOnly: Boolean = false,
    val isLocked: Boolean = false,
    val network: WalletNetwork = WalletNetwork.BITCOIN,
    val createdAt: Long = System.currentTimeMillis(),
    val masterFingerprint: String? = null, // Master key fingerprint (8 hex chars) for watch-only wallets
    val seedFormat: SeedFormat = SeedFormat.BIP39,
    val gapLimit: Int = DEFAULT_GAP_LIMIT,
    val policyType: WalletPolicyType = WalletPolicyType.SINGLE_SIG,
    val multisigThreshold: Int? = null,
    val multisigTotalCosigners: Int? = null,
    val multisigScriptType: MultisigScriptType? = null,
    val localCosignerFingerprint: String? = null,
    /** All quorum cosigners whose private key this device holds (multisig). */
    val localCosignerFingerprints: List<String> = emptyList(),
    val walletKind: WalletKind = WalletKind.BITCOIN,
    /** Block height the wallet is known to have no history before. */
    val birthdayHeight: Int? = null,
) {
    fun inputDerivationPath(
        change: Boolean,
        index: Long,
    ): String {
        val branch = if (change) 1L else 0L
        val defaultBase =
            when (seedFormat) {
                SeedFormat.ELECTRUM_STANDARD -> "m"
                SeedFormat.ELECTRUM_SEGWIT -> "m/0'"
                SeedFormat.BIP39 -> addressType.defaultPath
            }
        val base = derivationPath.trim().ifBlank { defaultBase }
        if (seedFormat == SeedFormat.ELECTRUM_STANDARD && (base == "m" || base == "m/")) {
            return "m/$branch/$index"
        }
        if (seedFormat == SeedFormat.ELECTRUM_SEGWIT && base == "m/0'") {
            return "m/0'/$branch/$index"
        }
        val branchPath =
            if (base.endsWith("/0") || base.endsWith("/1")) {
                base.dropLast(2) + "/$branch"
            } else {
                "$base/$branch"
            }
        return "$branchPath/$index"
    }

    fun canEditDerivationPath(): Boolean =
        walletKind == WalletKind.BITCOIN &&
            policyType == WalletPolicyType.SINGLE_SIG &&
            derivationPath != "single" &&
            derivationPath != "liquid_ct" &&
            derivationPath != "lightning_node" &&
            derivationPath != "multisig"

    fun defaultDerivationPath(): String =
        when (seedFormat) {
            SeedFormat.BIP39 -> addressType.defaultPath
            SeedFormat.ELECTRUM_STANDARD -> "m"
            SeedFormat.ELECTRUM_SEGWIT -> "m/0'"
        }

    companion object {
        const val DEFAULT_GAP_LIMIT = 20
        // Upper bound for address discovery. Every revealed address is derived,
        // persisted, and (L1) subscribed for push notifications, and BDK's native
        // lookahead is sized from this value - an unbounded setting can stall
        // wallet load and connect for minutes.
        const val MAX_GAP_LIMIT = 5000
    }
}

/**
 * Address with optional label for display
 */
data class ReceiveAddressInfo(
    val address: String,
    val label: String? = null,
    val isUsed: Boolean = false,
)

/**
 * Represents the current state of the wallet
 */
data class WalletState(
    val isInitialized: Boolean = false,
    val wallets: List<StoredWallet> = emptyList(),
    val activeWallet: StoredWallet? = null,
    val balanceSats: ULong = 0UL,
    val pendingIncomingSats: ULong = 0UL,
    val pendingOutgoingSats: ULong = 0UL,
    val isTransactionHistoryLoading: Boolean = false,
    val transactions: List<TransactionDetails> = emptyList(),
    val currentAddress: String? = null,
    val currentAddressInfo: ReceiveAddressInfo? = null,
    val silentPaymentAddress: String? = null,
    /** BIP-352 labeled receive addresses, sorted by label. */
    val silentPaymentLabels: List<SilentPaymentLabel> = emptyList(),
    /** False when the connected server rejects the labels array. */
    val silentPaymentLabelsSupported: Boolean = true,
    val silentPaymentsSupported: Boolean? = null,
    val canReceiveSilentPayments: Boolean = false,
    val isSyncing: Boolean = false,
    val isFullSyncing: Boolean = false,
    val syncProgress: SyncProgress? = null,
    val lastSyncTimestamp: Long? = null,
    val blockHeight: UInt? = null,
    val error: String? = null,
)

/**
 * Granular sync progress across the entire sync pipeline.
 *
 * Phases (with approximate overall progress weights):
 *   0%–50%  Scanning addresses (BDK inspectSpks callback)
 *  50%–60%  Applying updates
 *  60%–70%  Saving to database
 *  70%–90%  Processing transactions (expensive for large wallets)
 *  90%–100% Refreshing address cache
 */
data class SyncProgress(
    val current: ULong = 0UL,
    val total: ULong = 0UL,
    val keychain: String? = null,
    /** Human-readable label for the current pipeline step */
    val status: String? = null,
)

/**
 * Transaction details for display
 */
data class TransactionDetails(
    val txid: String,
    val amountSats: Long, // Positive for received, negative for sent
    val fee: ULong?,
    val weight: ULong? = null, // Transaction weight in WU for fee rate calculation
    val confirmationTime: ConfirmationTime?,
    val isConfirmed: Boolean,
    val timestamp: Long?,
    val address: String? = null, // Recipient address (for sent) or receiving address (for received)
    val addressAmount: ULong? = null, // Amount sent to/received at the address
    val changeAddress: String? = null, // Change address for sent transactions (if applicable)
    val changeAmount: ULong? = null, // Amount returned as change
    val isSelfTransfer: Boolean = false, // True when sending to yourself (all outputs are yours)
    val swapDetails: LiquidSwapDetails? = null,
    /**
     * True when this L1 tx was initiated from the center Swap control
     * (Liquid chain swap, Spark transfer, or Ark transfer).
     */
    val isSwapHistory: Boolean = false,
    /** Unconfirmed outgoing tx eligible for RBF (Bump Fee). */
    val canRbf: Boolean = false,
    /** Unconfirmed incoming tx with wallet-owned outputs eligible for CPFP. */
    val canCpfp: Boolean = false,
    /** When set, this tx replaced a prior unconfirmed tx (e.g. after RBF). */
    val replacesTxid: String? = null,
    /** True when this L1 transaction settled a BIP77 Payjoin v2 session. */
    val isPayjoin: Boolean = false,
) {
    /** Ceiled vsize = ceil(weight / 4) matching Bitcoin Core / mempool.space */
    val vsize: Double?
        get() = if (weight != null && weight > 0UL) kotlin.math.ceil(weight.toDouble() / 4.0) else null

    /** Fee rate in sat/vB using ceiled vsize */
    val feeRate: Double?
        get() {
            val vs = vsize
            return if (fee != null && vs != null && vs > 0.0) fee.toDouble() / vs else null
        }
}

/**
 * Confirmation time information
 */
data class ConfirmationTime(
    val height: UInt,
    val timestamp: ULong,
)

/**
 * Network type for the wallet
 */
enum class WalletNetwork {
    BITCOIN,
}

/**
 * Electrum server configuration
 */
data class ElectrumConfig(
    val id: String? = null,
    val name: String? = null,
    val url: String,
    val port: Int = 50001,
    val useSsl: Boolean = false,
    val useTor: Boolean = false,
) {
    /**
     * Get the clean host URL (strip any protocol prefix)
     */
    fun cleanUrl(): String {
        return url
            .removePrefix("tcp://")
            .removePrefix("ssl://")
            .removePrefix("http://")
            .removePrefix("https://")
            .trim()
            .trimEnd('/')
    }

    /**
     * Generate a display name if none provided
     */
    fun displayName(): String {
        return if (!name.isNullOrBlank()) name else "${cleanUrl()}:$port"
    }

    /**
     * Check if this is an onion address
     */
    fun isOnionAddress(): Boolean {
        return cleanUrl().endsWith(".onion")
    }
}

/**
 * Result wrapper for wallet operations
 */
sealed class WalletResult<out T> {
    data class Success<T>(val data: T) : WalletResult<T>()

    data class Error(val message: String, val exception: Throwable? = null) : WalletResult<Nothing>()
}

/**
 * Import wallet configuration
 */
data class WalletImportConfig(
    val name: String,
    val keyMaterial: String, // Mnemonic, extended public key, WIF private key, or Bitcoin address
    val addressType: AddressType = AddressType.SEGWIT,
    val passphrase: String? = null,
    val customDerivationPath: String? = null,
    val network: WalletNetwork = WalletNetwork.BITCOIN,
    val isWatchOnly: Boolean = false,
    val masterFingerprint: String? = null, // Master key fingerprint (8 hex chars) for hardware wallet PSBT signing
    val seedFormat: SeedFormat = SeedFormat.BIP39,
    val gapLimit: Int = StoredWallet.DEFAULT_GAP_LIMIT,
    val multisigConfig: MultisigWalletConfig? = null,
    val localCosignerKeyMaterial: String? = null,
    /** Block height the wallet is known to have no history before. */
    val birthdayHeight: Int? = null,
    /** True when the mnemonic was freshly generated in-app (no prior Ark mailbox history). */
    val isFreshlyGenerated: Boolean = false,
) {
    /** Redact sensitive fields to prevent accidental logging of key material. */
    override fun toString(): String =
        "WalletImportConfig(name=$name, addressType=$addressType, network=$network, " +
            "isWatchOnly=$isWatchOnly, hasPassphrase=${passphrase != null}, hasMultisig=${multisigConfig != null}, " +
            "seedFormat=$seedFormat, keyMaterial=[REDACTED ${keyMaterial.length} chars])"
}

/**
 * Wallet address with details for display
 */
data class WalletAddress(
    val address: String,
    val index: UInt,
    val keychain: KeychainType,
    val label: String? = null,
    val balanceSats: ULong = 0UL,
    val transactionCount: Int = 0,
    val isUsed: Boolean = false,
    /** True for silent-payment outputs tracked outside the BDK wallet graph. */
    val isSilentPayment: Boolean = false,
)

/**
 * Keychain type (receive or change)
 */
enum class KeychainType {
    EXTERNAL, // Receive addresses
    INTERNAL, // Change addresses
}

/**
 * UTXO (Unspent Transaction Output) details
 */
data class UtxoInfo(
    val outpoint: String, // txid:vout format
    val txid: String,
    val vout: UInt,
    val address: String,
    val amountSats: ULong,
    val label: String? = null,
    val isConfirmed: Boolean,
    val isFrozen: Boolean = false,
    /**
     * True when this UTXO matches the dusting-attack heuristic
     * (see `DustPolicy`) - small, externally-funded, uneconomical to spend
     * alone. Computed at mapping time, never persisted. Flagged dust is
     * excluded from automatic coin selection (unless the user opts in)
     * and warns on manual selection - it is NOT auto-frozen.
     */
    val isSuspectedDust: Boolean = false,
    val assetId: String? = null,
    /** Unix seconds when the parent tx was confirmed (or first seen if unconfirmed). */
    val timestamp: Long? = null,
    /**
     * True for silent-payment outputs tracked outside the BDK wallet graph.
     * Such UTXOs cannot back flows that sign through the BDK hot wallet
     * (e.g. Spark exit CPFP funding) and must be filtered out of them.
     */
    val isSilentPayment: Boolean = false,
    /**
     * True when this UTXO is reserved by an active in-progress BIP77 Payjoin
     * session (as sender original input or receiver contributed input).
     */
    val isPayjoinReserved: Boolean = false,
)

/**
 * Fee rate estimates from mempool API
 */
data class FeeEstimates(
    val fastestFee: Double, // High priority target
    val halfHourFee: Double, // Medium priority target
    val hourFee: Double, // Low priority target
    val minimumFee: Double, // Minimum/economy fee
    val timestamp: Long = System.currentTimeMillis(),
    val source: FeeEstimateSource = FeeEstimateSource.MEMPOOL_SPACE,
) {
    /** True when all priority levels report the same rate (common in low-fee mempools via Electrum) */
    val isUniform: Boolean
        get() = fastestFee == halfHourFee && halfHourFee == hourFee
}

/**
 * Where the fee estimates came from - affects UI labels
 */
enum class FeeEstimateSource {
    MEMPOOL_SPACE,
    ELECTRUM_SERVER,
    SPARK_SERVICE,
}

/**
 * Result wrapper for fee estimation
 */
sealed class FeeEstimationResult {
    data class Success(val estimates: FeeEstimates) : FeeEstimationResult()

    data class Error(val message: String) : FeeEstimationResult()

    data object Loading : FeeEstimationResult()

    data object Disabled : FeeEstimationResult()
}

/**
 * A single recipient in a transaction (address + amount).
 * Used for both single and multi-recipient sends.
 */
data class Recipient(
    val address: String,
    val amountSats: ULong,
    val assetId: String? = null,
)

data class SilentPaymentUtxo(
    val txid: String,
    val vout: Int,
    val valueSats: ULong,
    val scriptPubKeyHex: String,
    val tweakKeyHex: String,
    val tweakIndex: Int,
    val isChange: Boolean,
    val height: Int,
    val spent: Boolean = false,
    val spendTxid: String? = null,
    val spendFeeSats: ULong? = null,
    val spendAddress: String? = null,
    val spendTimestamp: Long? = null,
    val spendHeight: Int = 0,
    val timestamp: Long? = null,
    /** BIP-352 label this output was found under. Null = unlabeled, 0 = change. */
    val label: Int? = null,
) {
    val outpoint: String get() = "$txid:$vout"
}

/**
 * BIP-352 labeled receive address. The label index is protocol data; [name] is
 * the user-visible attribution and is not encoded in the address.
 */
data class SilentPaymentLabel(
    val label: Int,
    val name: String,
    val address: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * A Frigate history item whose transaction could not be fetched yet.
 * Retried on every SP push/refresh until it scans or expires - a transient
 * fetch failure must never permanently drop a receive.
 *
 * [lastSeenMs] tracks the most recent server advertisement (0 = never
 * re-advertised since queueing); expiry is measured from the last sighting,
 * not from first sighting, so a continuously advertised receive is retried
 * indefinitely instead of aging out of the queue.
 */
data class SilentPaymentPendingItem(
    val txHash: String,
    val tweakKey: String,
    val height: Int,
    val firstSeenMs: Long,
    val lastSeenMs: Long = 0L,
) {
    /** Most recent evidence the transaction still exists server-side. */
    val lastAdvertisedMs: Long get() = maxOf(lastSeenMs, firstSeenMs)
}

/**
 * Details extracted from a created PSBT for display purposes.
 * Contains the actual fee/amounts computed by BDK's TxBuilder,
 * which may differ from the client-side estimates shown on the send screen.
 */
data class PsbtDetails(
    val psbtBase64: String,
    val signerExportPsbtBase64: String,
    val feeSats: ULong,
    val recipientAddress: String,
    val recipientAmountSats: ULong,
    val changeAmountSats: ULong?,
    val totalInputSats: ULong,
    val psbtId: String? = null,
    val presentSignatures: Int = 0,
    val requiredSignatures: Int? = null,
    val changeAddress: String? = null,
    val changeIsMine: Boolean = true,
)

/**
 * A fully-signed Ark board funding transaction that has NOT been broadcast yet.
 * The signed PSBT is handed to Bark `boardPsbt` first (it commits to this exact
 * txid), and only broadcast afterwards via [broadcastSignedBoardFundingTx].
 */
data class SignedBoardFunding(
    val signedPsbtBase64: String,
    val txid: String,
    val feeSats: Long,
    val recipientAmountSats: Long,
)

/**
 * A fully-signed Layer 1 send that has NOT been broadcast yet. Built when the
 * user checks "Sign transaction" on the review dialog; [broadcastSignedBitcoinSend]
 * broadcasts exactly these bytes.
 */
data class SignedBitcoinSend(
    val signedPsbtBase64: String,
    val unsignedPsbtBase64: String,
    val txid: String,
    val feeSats: Long,
    /** Ceiled vsize (ceil(weight/4)) of the signed transaction. */
    val vsize: Double,
    val recipients: List<Recipient>,
    val walletId: String,
)

/**
 * One wallet UTXO consumed by a transaction build, resolved for the send review.
 * [amountSats] is null when the outpoint is not in the wallet's UTXO set (for
 * example an externally funded input), so the row can omit the amount.
 */
data class ReviewInput(
    val outpoint: String,
    val amountSats: ULong? = null,
)

/**
 * Result of a dry-run transaction build for accurate fee estimation.
 * Built by BDK's TxBuilder without signing or broadcasting.
 */
data class DryRunResult(
    val feeSats: Long,
    val changeSats: Long,
    val changeAddress: String? = null,
    val hasChange: Boolean,
    val numInputs: Int,
    val txVBytes: Double,
    val effectiveFeeRate: Double,
    val recipientAmountSats: Long,
    val error: String? = null, // Non-null when the dry-run failed (e.g. insufficient funds)
    /** Wallet UTXOs this build spends, in selection order. */
    val inputs: List<ReviewInput> = emptyList(),
) {
    val isError: Boolean get() = error != null

    companion object {
        /** Create an error-only result when TxBuilder.finish() fails */
        fun error(message: String) =
            DryRunResult(
                feeSats = 0L,
                changeSats = 0L,
                changeAddress = null,
                hasChange = false,
                numInputs = 0,
                txVBytes = 0.0,
                effectiveFeeRate = 0.0,
                recipientAmountSats = 0L,
                error = message,
            )
    }
}
