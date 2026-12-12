package github.aeonbtc.ibiswallet.data.model

/**
 * Unilateral exit (emergency recovery) models for Spark.
 *
 * A unilateral exit moves the Spark balance on-chain without operator
 * cooperation. The SDK only builds and signs the transaction set - the user
 * broadcasts each step manually (package pairs need a package-relay node).
 */
enum class SparkExitLeafScope {
    /** Every leaf worth recovering, including ones still in the balance. */
    AUTO,

    /** Only funds that already left the balance (cooperative recovery). */
    RECOVERABLE_ONLY,
    SPECIFIC,
}

data class SparkExitBranchFunding(
    val leafId: String,
    val fundingSats: Long,
)

/** How the SDK recovers a leaf (Breez 0.27 `RecoveryMethod`). */
enum class SparkExitLeafMethod {
    /** Operators co-sign one transaction paid from the leaf value. No funding. */
    COOPERATIVE,

    /** The leaf's pre-signed transactions, fee-bumped from L1 funding. */
    UNILATERAL,
}

data class SparkExitQuotedLeaf(
    val leafId: String,
    val valueSats: Long,
    val method: SparkExitLeafMethod = SparkExitLeafMethod.UNILATERAL,
)

/** Why the SDK left a selected leaf out of the quote. */
enum class SparkExitSkipReason {
    FEE_EXCEEDS_VALUE,
    FUNDS_NOT_FOUND,
    UNVERIFIED,
    NOT_RECOVERABLE,
}

data class SparkExitSkippedLeaf(
    val leafId: String,
    val valueSats: Long,
    val reason: SparkExitSkipReason,
)

/**
 * What the chain has already done to the quoted leaves, read while preparing
 * (Breez 0.26 `exitChainState`). Steps already on-chain are not rebuilt, which
 * is why a partially-exited tree quotes a lower fee than a fresh one.
 */
data class SparkExitChainProgress(
    val confirmedNodes: Int = 0,
    val refundsOnChain: Int = 0,
    val refundsSwept: Int = 0,
    val stoppedLeaves: Int = 0,
    /** Some steps could not be read - statuses built over them are unverified. */
    val hasUnverified: Boolean = false,
) {
    val hasProgress: Boolean
        get() = confirmedNodes > 0 || refundsOnChain > 0 || refundsSwept > 0 || stoppedLeaves > 0

    /** Steps the chain already covers, for the one-line quote-card summary. */
    val onChainSteps: Int
        get() = confirmedNodes + refundsOnChain + refundsSwept
}

data class SparkExitQuote(
    val leafIds: List<String>,
    val leaves: List<SparkExitQuotedLeaf>,
    val recoverableValueSats: Long,
    val totalFeeSats: Long,
    val fanoutFeeSats: Long,
    val singleUtxoFundingSats: Long,
    val perBranchFunding: List<SparkExitBranchFunding>,
    val feeRateSatPerVb: Long,
    val destination: String,
    /** Chain progress read at quote time; null when nothing is on-chain yet. */
    val chainProgress: SparkExitChainProgress? = null,
    /**
     * Fee split (Breez 0.25+) - the CPFP part is paid from funding UTXOs and
     * does not reduce recovery; the sweep part is taken from the recovered
     * value, so `recoverableValueSats - sweepFeeSats` is what reaches
     * [destination] before unspent funding change is added back.
     */
    val cpfpFeeSats: Long = 0L,
    val sweepFeeSats: Long = 0L,
    /** Paid from cooperative leaves' own value (Breez 0.27+). */
    val cooperativeFeeSats: Long = 0L,
    /** Paid from unilateral leaves' own value before the sweep (Breez 0.27+). */
    val refundFeeSats: Long = 0L,
    /**
     * False when no step of the recovery has a CPFP child (cooperative-only
     * recoveries) - no L1 funding is needed. Older snapshots default from the
     * funding fields they carry.
     */
    val fundingRequired: Boolean = singleUtxoFundingSats > 0L || perBranchFunding.isNotEmpty(),
    /** Selected leaves the SDK left out, with reasons (Breez 0.27+). */
    val skippedLeaves: List<SparkExitSkippedLeaf> = emptyList(),
) {
    /**
     * Fees taken from the recovered value (not from funding UTXOs) - what is
     * subtracted from [recoverableValueSats] on the way to the destination.
     */
    val valueFeeSats: Long
        get() = cooperativeFeeSats + refundFeeSats + sweepFeeSats

    val skippedValueSats: Long
        get() = skippedLeaves.sumOf { it.valueSats }
}

data class SparkExitFundingUtxo(
    val txid: String,
    val vout: UInt,
    val valueSats: Long,
    val scriptPubkeyHex: String,
    val signedInputWeight: Long,
)

/**
 * Live L1 wallet view of a UTXO, used to re-validate exit funding at build
 * time. The funding picker runs on a snapshot that can go stale (spent,
 * frozen, or reorged out from under the quote); the repository rejects builds
 * whose inputs are no longer usable instead of failing inside the SDK.
 */
data class SparkExitLiveUtxo(
    val outpoint: String,
    val isConfirmed: Boolean,
    val isFrozen: Boolean,
)

enum class SparkExitTxKind {
    COOPERATIVE,
    FAN_OUT,
    NODE,
    REFUND,
    SWEEP,
}

enum class SparkExitTxStatus {
    CONFIRMED,
    READY,
    WAITING_FOR_DEPENDENCIES,
    WAITING_FOR_TIMELOCK,
    UNVERIFIED,
}

data class SparkExitTx(
    val txid: String,
    val txHex: String,
    val cpfpTxHex: String? = null,
    val kind: SparkExitTxKind,
    val nodeId: String? = null,
    val dependsOn: List<String> = emptyList(),
    val csvTimelockBlocks: UInt? = null,
    val status: SparkExitTxStatus = SparkExitTxStatus.READY,
    /** Chain height the tx confirmed at (CONFIRMED only, when reported). */
    val blockHeight: UInt? = null,
    /**
     * First block that can include the tx (WAITING_FOR_TIMELOCK only, when
     * the chain service could resolve it).
     */
    val spendableAtHeight: UInt? = null,
)

sealed interface SparkExitFlowState {
    data object Idle : SparkExitFlowState

    data object Quoting : SparkExitFlowState

    data class QuoteReady(
        val quote: SparkExitQuote,
    ) : SparkExitFlowState

    data object Building : SparkExitFlowState

    /**
     * Signed set ready. Statuses come from the SDK (`check_recover_funds`
     * refreshes them against the chain); there are no manual broadcast flags
     *: resending an already-sent step is harmless, so progress is chain
     * truth, never self-attested clicks.
     */
    data class InProgress(
        val txs: List<SparkExitTx>,
        val recoverableValueSats: Long,
        val totalFeeSats: Long,
        val feeRateSatPerVb: Long,
        val destination: String,
        val leafIds: List<String>,
        /** Fee split for the breakdown display (see [SparkExitQuote]). */
        val cpfpFeeSats: Long = 0L,
        val fanoutFeeSats: Long = 0L,
        val sweepFeeSats: Long = 0L,
        val cooperativeFeeSats: Long = 0L,
        val refundFeeSats: Long = 0L,
        /** Cooperative recoveries the operators did not co-sign (build time only). */
        val failedCooperativeLeaves: Int = 0,
    ) : SparkExitFlowState

    /**
     * The stored exit cannot finish as it stands (chain diverged - a foreign
     * spend, an external fee bump, or funding spent elsewhere). Funds are not
     * lost - rebuild the same leaves and the SDK picks up from wherever the
     * money is. Persisted progress is kept until a rebuild replaces it.
     * [quote] is the last checked context (leaves, destination, fee rate,
     * funding splits, amounts) the rebuild reuses.
     */
    data class RedoRequired(
        val reason: SparkExitRedoReason,
        val quote: SparkExitQuote,
    ) : SparkExitFlowState

    data class Completed(
        val sweepTxid: String?,
    ) : SparkExitFlowState

    data class Failed(
        val message: String,
    ) : SparkExitFlowState
}

enum class SparkExitRedoReason {
    /** Chain no longer matches the stored exit - rebuild to continue. */
    ON_CHAIN_STATE_DIVERGED,

    /** Pre-0.25 snapshot - transactions cannot be checked, rebuild instead. */
    SCHEMA_UPGRADED,
}

/**
 * A rebuild found nothing to sign because the exit already finished on-chain
 * (0.26 quotes skip already-swept leaves). Not an error - the funds are at
 * the destination. Carries the sweep txid when the stored set names it.
 */
class SparkExitAlreadyCompleteException(val sweepTxid: String? = null) :
    IllegalStateException("Exit already complete - check status instead")
