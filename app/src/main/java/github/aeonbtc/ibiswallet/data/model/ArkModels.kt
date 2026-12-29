package github.aeonbtc.ibiswallet.data.model

/**
 * Ark (Bark) wallet models. Mainnet-only Layer 2 provider.
 *
 * Balance categories mirror Bark's Balance breakdown. Movement rows are wallet
 * history entries from the Bark DB (not on-chain txs).
 */

object ArkDefaults {
    const val SERVER_ADDRESS = "https://ark.second.tech"
    /** Default Esplora for Ark - same operator as the ASP. */
    const val ESPLORA_ADDRESS = "https://mempool.second.tech/api"
    const val ESPLORA_MEMPOOL_SPACE = "https://mempool.space/api"
    const val ESPLORA_MEMPOOL_ONION =
        "http://mempoolhqx4isw62xs7abwphsq7ldayuidyx2v2oethdhhj6mlo2r6ad.onion/api"
    const val USER_AGENT = "ibis-wallet/5.0"

    /** Ark explorer pages are keyed by VTXO outpoint on rbitcoin.space. */
    const val EXPLORER_URL = "https://rbitcoin.space"
    const val EXPLORER_ONION =
        "http://7zsiqhi2bnfvwxwpvxu7zfjqra7boz6xahhjaq3nr4dehepfgt2sjtqd.onion"

    /**
     * rbitcoin.space (same operator as the default ASP) also serves the mempool-style
     * Esplora API under `/api`. The Tor variant is the explorer's hidden service - the
     * base host alone returns the explorer UI, so `/api` is part of the Esplora base.
     */
    const val ESPLORA_RBITCOIN = "$EXPLORER_URL/api"
    const val ESPLORA_RBITCOIN_ONION = "$EXPLORER_ONION/api"

    /** Clearnet fallbacks only - onion is opt-in (needs Tor). Preferred first. */
    val ESPLORA_FALLBACKS: List<String> =
        listOf(
            ESPLORA_ADDRESS,
            ESPLORA_MEMPOOL_SPACE,
            ESPLORA_RBITCOIN,
        )
}

/** Preset Esplora endpoints shown in the Ark connection picker. */
enum class ArkEsploraPreset(
    val id: String,
    val label: String,
    val url: String,
    /** Tor mirror picked by the inline toggle - never listed as its own option. */
    val isOnionVariant: Boolean = false,
) {
    SECOND_TECH(
        id = "second_tech",
        label = "mempool.second.tech",
        url = ArkDefaults.ESPLORA_ADDRESS,
    ),
    MEMPOOL_SPACE(
        id = "mempool_space",
        label = "mempool.space",
        url = ArkDefaults.ESPLORA_MEMPOOL_SPACE,
    ),
    MEMPOOL_ONION(
        id = "mempool_onion",
        label = "mempool.space (Onion)",
        url = ArkDefaults.ESPLORA_MEMPOOL_ONION,
        isOnionVariant = true,
    ),
    RBITCOIN_SPACE(
        id = "rbitcoin_space",
        label = "rbitcoin.space",
        url = ArkDefaults.ESPLORA_RBITCOIN,
    ),
    RBITCOIN_ONION(
        id = "rbitcoin_onion",
        label = "rbitcoin.space (Onion)",
        url = ArkDefaults.ESPLORA_RBITCOIN_ONION,
        isOnionVariant = true,
    ),
    ;

    companion object {
        fun match(url: String): ArkEsploraPreset? {
            val normalized = url.trim().trimEnd('/').lowercase()
            return entries.firstOrNull { it.url.trimEnd('/').lowercase() == normalized }
        }

        /** Tor mirror of a clearnet preset, or null when that endpoint has no onion. */
        fun onionVariantOf(preset: ArkEsploraPreset?): ArkEsploraPreset? =
            when (preset) {
                MEMPOOL_SPACE -> MEMPOOL_ONION
                RBITCOIN_SPACE -> RBITCOIN_ONION
                else -> null
            }

        /** Clearnet preset behind an onion preset (identity for everything else). */
        fun clearnetOf(preset: ArkEsploraPreset?): ArkEsploraPreset? =
            when (preset) {
                MEMPOOL_ONION -> MEMPOOL_SPACE
                RBITCOIN_ONION -> RBITCOIN_SPACE
                else -> preset
            }
    }
}

data class ArkServerConfig(
    val serverAddress: String = ArkDefaults.SERVER_ADDRESS,
    val esploraAddress: String = ArkDefaults.ESPLORA_ADDRESS,
)

data class ArkWalletState(
    val walletId: String? = null,
    val isInitialized: Boolean = false,
    /** Balance sync spinner - mailbox, ASP hydrate, refresh. Not the connection pill. */
    val isSyncing: Boolean = false,
    /** Connection pill - ASP / session liveness only. */
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val fingerprint: String? = null,
    val spendableSats: Long = 0,
    val pendingInRoundSats: Long = 0,
    val pendingBoardSats: Long = 0,
    val pendingExitSats: Long = 0,
    val pendingLightningSendSats: Long = 0,
    val claimableLightningReceiveSats: Long = 0,
    /**
     * Sats in VTXOs that cannot be sent out-of-round until refreshed (expired or
     * at the server's exit-depth limit). bark 0.8.0+ excludes these from
     * [spendableSats], so they are tracked separately to keep them in
     * [totalSats] - they are owned and still refreshable/exit-able.
     */
    val needsRefreshSats: Long = 0,
    /** Sats locked in an outgoing arkoor payment that has not completed yet. */
    val pendingArkoorSendSats: Long = 0,
    /** Sats locked in an offboard whose transaction has not been broadcast yet. */
    val pendingOffboardSats: Long = 0,
    /** Confirmed BTC sitting in Bark's on-chain wallet waiting to board into VTXOs. */
    val onchainConfirmedSats: Long = 0,
    /** Unconfirmed BTC on Bark's deposit address (L1 funding not yet confirmed/visible). */
    val onchainPendingSats: Long = 0,
    /** Unspent outputs on Bark deposit addresses (Esplora); empty until refreshed. */
    val onchainUtxos: List<ArkOnchainUtxo> = emptyList(),
    val movements: List<ArkMovement> = emptyList(),
    val vtxos: List<ArkVtxo> = emptyList(),
    val vtxosToRefresh: List<ArkVtxo> = emptyList(),
    /** Near-expiry VTXOs (soft warning before required refresh). */
    val expiringSoonVtxos: List<ArkVtxo> = emptyList(),
    /**
     * Live VTXOs at or past expiry height that the server can sweep.
     * Per Bark docs they remain spendable/exitable until swept or forfeited -
     * cooperative refresh may still succeed, unilateral exit is guaranteed.
     */
    val expiredVtxos: List<ArkVtxo> = emptyList(),
    val exitVtxos: List<ArkExitVtxo> = emptyList(),
    val claimableExitVtxos: List<ArkExitVtxo> = emptyList(),
    val hasPendingExits: Boolean = false,
    /** Bark bundled on-chain wallet is open (boarding + unilateral exit). */
    val onchainWalletOpen: Boolean = false,
    /** Last resolved CPFP fee rate for exit progress (sat/vB). */
    val exitFeeRateSatPerVb: Long = 0L,
    /** Auto refresh skipped or failed; Balance should still show the due banner. */
    val autoRefreshNeedsAttention: Boolean = false,
    val nextRefreshHeight: Int? = null,
    val firstExpiringHeight: Int? = null,
    /** Optional tip estimate (when known from exit progress / cache); used for distance UI. */
    val chainTipHeight: Int? = null,
    val isAutoRefreshing: Boolean = false,
    /**
     * VTXO ids submitted for a refresh round that has not finished yet.
     * Used for list badges and to block another manual refresh of the same outputs.
     */
    val pendingRefreshVtxoIds: List<String> = emptyList(),
    /** Scheduled height for [pendingRefreshVtxoIds] when using height-priced delegated refresh. */
    val pendingRefreshScheduledHeight: Int? = null,
    /**
     * True when a refresh participation is tracked but does not expose its input
     * ids yet (restored scheduled round - Bark only locks them when it starts).
     * Re-refresh is blocked and the stale-participation recovery stays reachable.
     * Transient - never cached.
     */
    val pendingRefreshUntargetedRound: Boolean = false,
    /**
     * VTXO ids backed by a board whose funding tx has not yet reached the ASP's
     * required confirmations. Bark keeps them [ArkVtxo.state] `Locked`, so they are
     * never spendable/refreshable/exit-eligible - the UI labels them as boarding
     * instead of the generic locked ("pending round") copy.
     */
    val pendingBoardVtxoIds: List<String> = emptyList(),
    /**
     * In-progress boards with their live Ark-Esplora confirmation depth. Empty
     * when nothing is boarding. Transient - never cached (depth would go stale).
     */
    val pendingBoards: List<ArkPendingBoard> = emptyList(),
    /** Ark Esplora actually used for the pending-board depth in this paint. */
    val activeEsploraUrl: String? = null,
    val currentAddress: String? = null,
    val serverAddress: String? = null,
    val lastSyncTimestamp: Long = 0,
    val error: String? = null,
    val backupConfigured: Boolean = false,
    /**
     * True after this session successfully hydrated balance/history from the ASP
     * (reconnectServer + sync / mailbox). Local Bark DB and SecureStorage cache are
     * paint-only until this is true. External arkdb backups are disaster-only.
     */
    val aspHydrated: Boolean = false,
    /** ASP min board (deposit) amount from [uniffi.bark.ArkInfo.minBoardAmountSats]; null until known. */
    val minBoardAmountSats: Long? = null,
    /** ASP max VTXO amount from [uniffi.bark.ArkInfo.maxVtxoAmountSats]; null when the server sets no cap. */
    val maxVtxoAmountSats: Long? = null,
    /**
     * ASP required on-chain confirmations before a deposit can board
     * ([uniffi.bark.ArkInfo.requiredBoardConfirmations]); null until known.
     */
    val requiredBoardConfirmations: Int? = null,
    /**
     * ASP unilateral-exit relative timelock in blocks
     * ([uniffi.bark.ArkInfo.vtxoExitDelta]); null until known.
     */
    val exitDeltaBlocks: Int? = null,
    /**
     * ASP round cadence in seconds ([uniffi.bark.ArkInfo.roundIntervalSecs]);
     * null until known. Operator-configured - when the next round runs.
     */
    val roundIntervalSecs: Long? = null,
    /**
     * Exited VTXO ids the seed-mailbox scan reported but this session cannot find
     * live, progressing, or claimed. Restore the database backup to manage them.
     * Transient - recomputed every refresh, never cached.
     */
    val unrecoveredExitIds: List<String> = emptyList(),
    /**
     * True when SecureStorage holds a pre-broadcast/signed claim journal.
     * Transient - recomputed from sealed storage on every refresh, never cached.
     * Drives the explicit "discard saved claim" recovery action.
     */
    val pendingClaimPresent: Boolean = false,
) {
    val onchainTotalSats: Long
        get() = onchainConfirmedSats + onchainPendingSats

    /**
     * Header balance. Spendable + pending-in-round should be disjoint; during a refresh round
     * Bark can list the same VTXO in both - cap that pair by the live VTXO sum.
     */
    val totalSats: Long
        get() {
            val spendable = spendableSats.coerceAtLeast(0L)
            val needsRefresh = needsRefreshSats.coerceAtLeast(0L)
            val inRound = pendingInRoundSats.coerceAtLeast(0L)
            val lockedAndSpendable = spendable + needsRefresh + inRound
            val vtxoSum = vtxos.sumOf { it.amountSats.coerceAtLeast(0L) }
            val offchainCore =
                if (vtxoSum in 1L until lockedAndSpendable) {
                    vtxoSum
                } else {
                    lockedAndSpendable
                }
            return offchainCore +
                pendingBoardSats.coerceAtLeast(0L) +
                pendingExitSats.coerceAtLeast(0L) +
                pendingArkoorSendSats.coerceAtLeast(0L) +
                pendingOffboardSats.coerceAtLeast(0L) +
                pendingLightningSendSats.coerceAtLeast(0L) +
                claimableLightningReceiveSats.coerceAtLeast(0L) +
                onchainTotalSats
        }

    /** Due for refresh now - Bark [getVtxosToRefresh] (~216 blocks before expiry on mainnet). */
    val needsRefresh: Boolean
        get() = vtxosToRefresh.isNotEmpty()

    /** Recommended soon - not due yet, but nearing the refresh window. */
    val refreshSoon: Boolean
        get() =
            !needsRefresh &&
                (
                    expiringSoonVtxos.isNotEmpty() ||
                        blocksUntilRequiredRefresh?.let { it in 1..REFRESH_SOON_BLOCKS } == true
                )

    val blocksUntilRequiredRefresh: Int?
        get() {
            val next = nextRefreshHeight ?: return null
            val tip = chainTipHeight ?: return null
            return (next - tip).coerceAtLeast(0)
        }

    val hasClaimableExits: Boolean
        get() = claimableExitVtxos.isNotEmpty()

    /** Expired-but-unswept VTXOs still held live - refresh may still work, exit is guaranteed. */
    val hasExpiredVtxos: Boolean
        get() = expiredVtxos.isNotEmpty()

    val expiredSats: Long
        get() = expiredVtxos.sumOf { it.amountSats.coerceAtLeast(0L) }

    val hasInboundDeposit: Boolean
        get() = onchainTotalSats > 0L || pendingBoardSats > 0L

    /** Funds, VTXOs, movements, or exits - anything that warrants an Ark DB backup. */
    val hasVtxoActivity: Boolean
        get() =
            totalSats > 0L ||
                vtxos.isNotEmpty() ||
                movements.isNotEmpty() ||
                exitVtxos.isNotEmpty()

    companion object {
        /** Near-expiry scan window (~1.5 days); aligns with Bark 0.9.1 mainnet refresh threshold (216). */
        const val EXPIRING_SOON_THRESHOLD_BLOCKS: Int = 216

        /** “Recommended” banner - blocks until refresh becomes due. */
        const val REFRESH_SOON_BLOCKS: Int = 72
    }
}

data class ArkMovement(
    val id: Int,
    val status: String,
    val subsystemName: String,
    val subsystemKind: String,
    val intendedBalanceSats: Long,
    val effectiveBalanceSats: Long,
    val offchainFeeSats: Long,
    val sentToAddresses: List<String> = emptyList(),
    val receivedOnAddresses: List<String> = emptyList(),
    val createdAt: String,
    val updatedAt: String,
    val completedAt: String? = null,
    val paymentHash: String? = null,
    val lightningInvoice: String? = null,
    val lightningOffer: String? = null,
    val label: String? = null,
    /** Raw Bark movement metadata JSON (txid / vtxo ids / fees when present). */
    val metadataJson: String? = null,
    /** On-chain funding or exit txids parsed from metadata / Ibis L1 funding handoff. */
    val onchainTxids: List<String> = emptyList(),
    val inputVtxoIds: List<String> = emptyList(),
    val outputVtxoIds: List<String> = emptyList(),
    /** Optional on-chain fee sats when disclosed in metadata (else may be root offchainFeeSats). */
    val onchainFeeSats: Long? = null,
    /** Bark-created board transaction, distinct from the external funding transaction. */
    val boardTxid: String? = null,
    /**
     * For a manual (two-tx) board: the on-chain deposit tx that funded the board.
     * The deposit is painted as its own "Received" row and this board movement is
     * titled "Boarded". Null for single-tx (Swap) boards.
     */
    val boardFundingTxid: String? = null,
    /** Confirmations of the external transaction paying the Bark deposit address. */
    val fundingConfirmations: Int? = null,
    /** Actual confirmations of [boardTxid], fetched from the active Ark Esplora. */
    val boardConfirmations: Int? = null,
    /** Confirmation target advertised by the connected ASP. */
    val requiredBoardConfirmations: Int? = null,
) {
    fun displayBalanceSats(): Long =
        when {
            effectiveBalanceSats != 0L -> effectiveBalanceSats
            intendedBalanceSats != 0L -> intendedBalanceSats
            else -> 0L
        }
}

/** Final on-chain claim broadcast created after a unilateral exit becomes claimable. */
data class ArkExitClaimHistory(
    val txid: String,
    val destinationAddress: String,
    val amountSats: Long,
    val feeSats: Long,
    val vtxoIds: List<String>,
    val createdAt: String,
)

/**
 * Durable pre-broadcast claim attempt. Written before `signExitClaimInputs` returns
 * control to the network so a crash between sign and history-save never loses the
 * txid - it is derivable from [signedHex] and reconciled on the next load.
 */
data class ArkPendingClaim(
    val vtxoIds: List<String>,
    val destinationAddress: String,
    val amountSats: Long,
    val feeSats: Long,
    val feeRateSatPerVb: Long,
    val psbtBase64: String,
    val signedHex: String? = null,
    val txid: String? = null,
    val createdAt: String,
    val broadcastAccepted: Boolean = false,
)

/** Unspent output on a Bark on-chain deposit address (Esplora-sourced). */
data class ArkOnchainUtxo(
    val txid: String,
    val vout: Int,
    val amountSats: Long,
    val confirmations: Int,
    val address: String,
    val isConfirmed: Boolean,
) {
    val outpoint: String
        get() = "$txid:$vout"
}

/**
  * Below-min Bark on-chain deposit that was swept back to Layer 1 (not boarded).
  * Kept so history shows the outcome after the synthetic pending row is gone.
  */
data class ArkRecoveredOnchainDeposit(
    val fundingTxid: String,
    val amountSats: Long,
    val destinationAddress: String,
    val recoverTxid: String,
    val depositAddress: String? = null,
    val createdAt: String,
    val recoveredAt: String,
)

data class ArkVtxo(
    val id: String,
    val amountSats: Long,
    val expiryHeight: Int,
    val kind: String,
    val state: String,
    val exitDepth: Int,
    val exitTxWeightWu: Long,
    /** True once Bark has backed up this VTXO id and signed chain with the ASP. */
    val registered: Boolean = false,
)

/**
 * In-progress board (on-chain BTC being swept into a VTXO). Bark keeps the VTXO
 * `Locked` and only registers it once this transaction reaches the ASP's
 * required confirmations. A manual board has two transactions - the deposit and
 * this board tx - and only this one counts for the ASP threshold.
 */
data class ArkPendingBoard(
    val txid: String,
    val vtxoId: String,
    val amountSats: Long,
    /**
     * Confirmed depth from the active Ark Esplora. Null when it could not be
     * checked (provider unreachable) - never conflate that with 0.
     */
    val confirmations: Int?,
    val requiredConfirmations: Int,
) {
    val hasRequiredConfirmations: Boolean
        get() = confirmations != null && confirmations >= requiredConfirmations
}

/**
 * Manual (two-tx) board pairing: the on-chain deposit that funded the board and
 * the board tx that swept it into a VTXO. Swap boards are single-tx (the board tx
 * is the funding tx) and are never recorded here.
 */
data class ArkBoardFunding(
    val fundingTxid: String,
    val fundingVout: Int,
    val boardTxid: String,
    val amountSats: Long,
    val depositAddress: String? = null,
    val createdAt: String,
)

data class ArkExitVtxo(
    val vtxoId: String,
    val amountSats: Long,
    val state: String,
    val isClaimable: Boolean,
    val exitTxWeightWu: Long = 0L,
)

data class ArkExitProgress(
    val vtxoId: String,
    val state: String,
    val error: String? = null,
)

enum class ArkReceiveKind {
    ARK_ADDRESS,
    BOLT11_INVOICE,
    BITCOIN_ADDRESS,
}

/**
 * Dialog-independent authoritative unilateral-exit cost from Bark
 * `Wallet.estimateEmergencyExitFee` (bark-ffi 0.23+/bark 0.6.2+). The broadcast
 * leg is paid now from confirmed on-chain funds; the claim leg is deducted
 * later from the recovered value. Null legs mean the quote failed.
 */
data class ArkEmergencyExitFeeQuote(
    val vtxoIds: List<String>,
    val broadcastFeeSats: Long?,
    val claimFeeSats: Long?,
    val totalFeeSats: Long?,
    val feeRateSatPerVb: Long?,
    val txsToBroadcast: Long?,
    val fundable: Boolean?,
    val isQuoting: Boolean,
    val quotedAtMs: Long = System.currentTimeMillis(),
)

/**
 * One VTXO whose unilateral exit still has transactions awaiting confirmation,
 * from Bark `Wallet.remainingExitTransactions` (bark-ffi 0.27+/bark 0.8.1+).
 * [txids] is in broadcast order (parents first) and is empty once the whole
 * chain has confirmed.
 */
data class ArkRemainingExit(
    val vtxoId: String,
    val txids: List<String>,
)

/** A consensus-encoded exit transaction. [txHex] is signed data - never log it. */
data class ArkExitTransaction(
    val txid: String,
    val txHex: String,
)

/**
 * Read-only snapshot of the exit transactions Bark still needs confirmed,
 * so the user can see what is outstanding and broadcast it elsewhere if
 * needed. Process-lifetime UI state only - nothing here is persisted, and
 * nothing in it is ever signed again.
 */
data class ArkRemainingExitTransactions(
    val vtxoIds: List<String>,
    val exits: List<ArkRemainingExit>,
    val transactions: List<ArkExitTransaction>,
    val isLoading: Boolean = false,
    val error: String? = null,
    val loadedAtMs: Long = System.currentTimeMillis(),
) {
    /** Broadcast-order txids for [vtxoId]; empty when its chain is confirmed. */
    fun txidsFor(vtxoId: String): List<String> =
        exits.firstOrNull { it.vtxoId == vtxoId }?.txids.orEmpty()

    /** Hex of [txid], null when Bark did not include it in this snapshot. */
    fun txHexFor(txid: String): String? =
        transactions.firstOrNull { it.txid == txid }?.txHex

    /** Every unconfirmed transaction across the requested VTXOs, parents first. */
    val pendingTxids: List<String> get() = exits.flatMap { it.txids }
}

/** How much of a presigned exit chain Bark could fund and sign. */
enum class ArkPresignedExitStatus {
    /** Every package is signed - broadcast completes once [ArkPresignedExit.exitedInWave] confirms. */
    FULLY_SIGNED,

    /** Confirmed on-chain funds ran out mid-chain; [ArkPresignedExit.lastWave] holds the last signed package. */
    PARTIALLY_SIGNED,

    /** No package could be funded. */
    UNSIGNED,
}

/**
 * One VTXO's presigned exit chain from Bark `Wallet.presignEmergencyExit`
 * (bark-ffi 0.27+/bark 0.8.1+). [unsignedTxs] is the unfunded tail in broadcast
 * order - it still needs funding before it can be broadcast.
 */
data class ArkPresignedExit(
    val vtxoId: String,
    val status: ArkPresignedExitStatus,
    val exitedInWave: Int? = null,
    val lastWave: Int? = null,
    val totalFeeSats: Long? = null,
    val feeRateSatPerVb: Long? = null,
    val unsignedTxs: List<ArkExitTransaction> = emptyList(),
)

/**
 * One `(exit, child)` package. The exit tx is zero-fee, so it can never relay
 * alone: both txs go out together (`submitpackage`), and [packageFeeSats] pays
 * for the pair.
 */
data class ArkPresignedExitPackage(
    val vtxoId: String,
    val exit: ArkExitTransaction,
    val childTxid: String,
    val childTxHex: String,
    val packageFeeSats: Long,
)

/**
 * One broadcast step. Every package of a wave goes out together and must
 * confirm before the next wave; [inMempool] txs confirm with this wave.
 */
data class ArkPresignedWave(
    val index: Int,
    val packages: List<ArkPresignedExitPackage>,
    val inMempool: List<ArkExitTransaction> = emptyList(),
)

/**
 * Self-contained emergency-exit broadcast plan. Signed data only - nothing here
 * is a secret, but the hex is never logged. Persisted per wallet so it survives
 * a restart; regenerating is cheap and invalidates nothing.
 *
 * Presigning reveals the onchain change addresses the children pay to and
 * reserves no funds, so any later onchain spend can invalidate the unfunded
 * tail. A child Bark broadcast itself after presigning conflicts with the
 * presigned one on the same anchor - whichever confirms wins.
 */
data class ArkPresignedExitPlan(
    val vtxoIds: List<String>,
    val chainTipHeight: Int?,
    val feeRateSatPerVb: Long,
    val generatedAtMs: Long = System.currentTimeMillis(),
    val exits: List<ArkPresignedExit> = emptyList(),
    val waves: List<ArkPresignedWave> = emptyList(),
    val isSigning: Boolean = false,
    val error: String? = null,
) {
    val packageCount: Int get() = waves.sumOf { it.packages.size }

    val fullySignedCount: Int
        get() = exits.count { it.status == ArkPresignedExitStatus.FULLY_SIGNED }

    /** True when at least one package or mempool transaction can be broadcast now. */
    val hasBroadcastableWork: Boolean get() = packageCount > 0 || waves.any { it.inMempool.isNotEmpty() }

    /**
     * The plan no longer matches the wallet: the chain moved, or a VTXO it was
     * signed for is no longer spendable / exiting.
     */
    fun isStale(chainTipHeight: Int?, liveVtxoIds: Set<String>): Boolean =
        generatedAtMs <= 0L ||
            (this.chainTipHeight != null && chainTipHeight != null && this.chainTipHeight != chainTipHeight) ||
            vtxoIds.any { it !in liveVtxoIds }
}

sealed interface ArkSendState {
    data object Idle : ArkSendState

    data object Preparing : ArkSendState

    data class Preview(
        val destination: String,
        val amountSats: Long?,
        val feeSats: Long?,
        val method: String,
        val netAmountSats: Long? = null,
        val useAllFunds: Boolean = false,
        val label: String? = null,
        val walletId: String? = null,
        val sessionGeneration: Long = 0L,
    ) : ArkSendState

    /** Sequential multi-payment preview (Arkoor addresses only). */
    data class MultiPreview(
        val items: List<MultiItem>,
        val totalAmountSats: Long,
        val totalFeeSats: Long,
        val label: String? = null,
    ) : ArkSendState {
        data class MultiItem(
            val destination: String,
            val amountSats: Long,
            val feeSats: Long,
        )
    }

    data object Sending : ArkSendState

    data class MultiSending(
        val completed: Int,
        val total: Int,
    ) : ArkSendState

    data class Sent(
        val detail: String? = null,
    ) : ArkSendState

    data class MultiSent(
        val succeeded: Int,
        val failed: Int,
        val detail: String? = null,
    ) : ArkSendState

    data class Error(
        val message: String,
    ) : ArkSendState
}

sealed interface ArkReceiveState {
    data object Idle : ArkReceiveState

    data object Loading : ArkReceiveState

    data class Ready(
        val kind: ArkReceiveKind,
        val paymentRequest: String,
        val amountSats: Long? = null,
        val feeSats: Long = 0,
        val paymentHash: String? = null,
        /** Unix seconds the BOLT11 invoice stops being payable. */
        val expiresAtSecs: Long? = null,
    ) : ArkReceiveState

    data class Paid(
        val kind: ArkReceiveKind,
        val amountSats: Long,
        val paymentRequest: String? = null,
    ) : ArkReceiveState

    data class Error(
        val message: String,
    ) : ArkReceiveState
}

sealed interface ArkTransferState {
    data object Idle : ArkTransferState

    data object Preparing : ArkTransferState

    /**
     * Board funding destination minted by Bark for an externally-funded
     * (single-tx) board. The scalars must be echoed back unchanged to
     * `boardPsbt`, including on retries.
     */
    data class BoardFundingInfo(
        val address: String,
        val userPubkey: String,
        val expiryHeight: UInt,
        // New-protocol board cosign session (bark 0.9.2+ FFI carries it on
        // BoardFundingInfo); null for legacy funding addresses.
        val sessionEphemeralServerPubkey: String? = null,
        val sessionServerPubNonce: String? = null,
    )

    data class BoardPreview(
        val amountSats: Long,
        val feeSats: Long?,
        val netAmountSats: Long?,
        val boardAll: Boolean,
        /** Bark funding target - single-tx board funding address, or legacy on-chain deposit. */
        val bitcoinDepositAddress: String? = null,
        /** sat/vB inferred from fee when weight is known; otherwise null. */
        val feeRateSatPerVb: Double? = null,
        val grossAmountSats: Long? = null,
        /**
         * Present for single-tx boards - funding destination + echo-back scalars
         * for `boardPsbt`. Null means legacy 2-tx (fund deposit, board later).
         */
        val boardFunding: BoardFundingInfo? = null,
        /** Bark board fee component (ASP sweep + server fee) for fee breakdown. */
        val boardFeeSats: Long? = null,
        val walletId: String? = null,
        val sessionGeneration: Long = 0L,
    ) : ArkTransferState

    data class OffboardPreview(
        val destinationAddress: String,
        val amountSats: Long?,
        val feeSats: Long?,
        val netAmountSats: Long?,
        val offboardAll: Boolean,
        val feeRateSatPerVb: Double? = null,
        val grossAmountSats: Long? = null,
        val walletId: String? = null,
        val sessionGeneration: Long = 0L,
    ) : ArkTransferState

    data object InProgress : ArkTransferState

    data class Completed(
        val detail: String? = null,
    ) : ArkTransferState

    data class Error(
        val message: String,
    ) : ArkTransferState
}

/**
 * Pure policy for the board fee breakdown shown on the swap review dialog:
 * Layer 1 mining fee plus the Bark board fee component (ASP sweep + service
 * fee). No breakdown when the board component is absent or zero.
 */
object ArkBoardFeePolicy {
    /** True when a separate board-fee row should be shown. */
    fun hasBoardFeeBreakdown(boardFeeSats: Long?): Boolean = boardFeeSats != null && boardFeeSats > 0L

    /** Combined total shown in the review header/total rows. */
    fun combinedTotalFeeSats(l1FeeSats: Long, boardFeeSats: Long?): Long =
        if (hasBoardFeeBreakdown(boardFeeSats)) {
            l1FeeSats + (boardFeeSats ?: 0L)
        } else {
            l1FeeSats
        }
}

sealed interface ArkLifecycleState {
    data object Idle : ArkLifecycleState

    data object Loading : ArkLifecycleState

    data class RefreshPreview(
        val vtxoIds: List<String>,
        /** Immediate (next-round) fee quote; null while quoting or on failure. */
        val feeSats: Long?,
        val netAmountSats: Long?,
        val refreshAll: Boolean,
        /** When set, confirm uses Bark scheduled delegated refresh at this height. */
        val scheduledHeight: Int? = null,
        /** Server-schedule fee quote at [scheduledHeight]; null when no schedule or quote failed. */
        val scheduledFeeSats: Long? = null,
        val walletId: String? = null,
        val sessionGeneration: Long = 0L,
    ) : ArkLifecycleState

    data class ExitStarted(
        val vtxoIds: List<String>,
        val entireWallet: Boolean,
    ) : ArkLifecycleState

    data class ExitProgressing(
        val statuses: List<ArkExitProgress>,
    ) : ArkLifecycleState

    data class ClaimPreview(
        val vtxoIds: List<String>,
        val destinationAddress: String,
        val feeSats: Long,
        val feeRateSatPerVb: Long,
        val psbtBase64: String,
        /** Claimable total at quote time; ledger fallback if the live query fails. */
        val claimAmountSats: Long? = null,
        val walletId: String? = null,
        val sessionGeneration: Long = 0L,
    ) : ArkLifecycleState

    data object InProgress : ArkLifecycleState

    /** Bark accepted the delegated refresh; completion is tracked by normal wallet sync. */
    data class RefreshPending(
        val scheduledHeight: Int? = null,
        val vtxoIds: List<String> = emptyList(),
        /** True while the native round wait is still in flight (submitted, not finished). */
        val inFlight: Boolean = true,
        /**
         * True until the native submission call returns. The round is not durable
         * with the ASP during this window, so the UI must not claim it was submitted.
         */
        val submitting: Boolean = false,
    ) : ArkLifecycleState

    data class Completed(
        val detail: String? = null,
    ) : ArkLifecycleState

    data class Error(
        val message: String,
    ) : ArkLifecycleState
}

/**
 * Last mailbox rescan result, persisted per wallet so the Manage VTXOs screen
 * keeps the card and its scan time across screen exits and process restarts.
 */
data class ArkMailboxRescanSnapshot(
    val timestampMs: Long,
    val success: Boolean,
    val recovered: Int,
    val skipped: Int,
    val failed: Int,
    val detail: String,
)

sealed class ArkEvent {
    data class PaymentReceived(
        val amountSats: Long,
        val movementId: Int? = null,
    ) : ArkEvent()

    /** VTXOs are due for refresh ([getVtxosToRefresh] non-empty). */
    data class NeedsRefresh(
        val vtxoCount: Int,
        val nextRefreshHeight: Int? = null,
        val autoStarted: Boolean = false,
    ) : ArkEvent()

    /** Refresh recommended - approaching the due window, not expired yet. */
    data class RefreshSoon(
        val vtxoCount: Int,
        val blocksRemaining: Int? = null,
    ) : ArkEvent()

    data class RefreshCompleted(
        val detail: String? = null,
        val automatic: Boolean = false,
        /** True when ASP-delegated path was preferred (auto refresh always). */
        val delegated: Boolean = true,
    ) : ArkEvent()

    data class RefreshSubmitted(
        val automatic: Boolean = false,
        val scheduledHeight: Int? = null,
        val vtxoCount: Int = 0,
    ) : ArkEvent()

    data class RefreshFailed(
        val message: String,
        val automatic: Boolean = false,
        val delegated: Boolean = true,
    ) : ArkEvent()

    data class ExitProgressUpdate(
        val statuses: List<ArkExitProgress>,
    ) : ArkEvent()

    /** Mailbox recovery / Ark full sync finished. */
    data class MailboxRecoveryCompleted(
        val supported: Boolean,
        val detail: String? = null,
    ) : ArkEvent()

    data class MailboxRecoveryFailed(
        val message: String,
        val supported: Boolean,
    ) : ArkEvent()

    /**
     * A mailbox rescan was refused (wipe skipped) to protect in-flight
     * activity - pending refresh round, exit, board, or Lightning flow.
     */
    data class MailboxRescanBlocked(
        val message: String,
    ) : ArkEvent()

    /**
     * A cached receive address failed seed-ownership verification and was
     * replaced. The old address belonged to another seed, so payments to it
     * cannot be recovered by this wallet.
     */
    data object ForeignReceiveAddressRejected : ArkEvent()

    data object ArkDbExported : ArkEvent()

    data object ArkDbImported : ArkEvent()

    data class ArkDbTransferFailed(
        val message: String,
    ) : ArkEvent()

    /** Silent-friendly - auto snapshot written after VTXO activity. */
    data class ArkDbAutoBackedUp(
        val info: ArkAutoDbBackupInfo,
    ) : ArkEvent()

    data class ArkDbAutoBackupFailed(
        val message: String,
    ) : ArkEvent()

    /**
     * Clearnet Esplora fell back from the configured URL to another host.
     * Onion is never included in silent fallback.
     */
    data class EsploraFallbackUsed(
        val configuredUrl: String,
        val activeUrl: String,
    ) : ArkEvent()

    /**
     * Seed wallet opened off-chain-only (Bark could not init its on-chain wallet on any
     * Esplora host). BTC→Ark boarding is disabled until a re-open succeeds.
     */
    data class OnchainUnavailable(
        val message: String,
    ) : ArkEvent()

    /** User or auto-board submitted a boardAll / boardAmount successfully. */
    data class BoardSucceeded(
        val amountSats: Long,
        val boardTxid: String? = null,
    ) : ArkEvent()

    data class BoardFailed(
        val message: String,
    ) : ArkEvent()

    data class RecoverSucceeded(
        val txid: String,
    ) : ArkEvent()

    data class RecoverFailed(
        val message: String,
    ) : ArkEvent()
}

/** Latest external Ark DB auto-backup snapshot metadata for UI. */
data class ArkAutoDbBackupInfo(
    val fileName: String,
    val sizeBytes: Long,
    val timestampMs: Long,
    val snapshotCount: Int,
    /** True when ibis-ark-db-backup.zip is present alongside latest. */
    val hasBackupCopy: Boolean = snapshotCount >= 2,
)
