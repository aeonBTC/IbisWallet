package github.aeonbtc.ibiswallet.data.repository

/**
 * Classifies a send error before deciding whether to leave a failed-send
 * tombstone.
 *
 * Bark persists Arkoor sends as wallet actions. A thrown error can arrive after
 * cosigning (inputs already spent server-side, destination VTXOs registered)
 * or from a lost response; in those cases the payment may still complete. A
 * tombstone would hide that pending movement and invite a blind retry, which
 * can pay twice. Only clearly local/validation failures may be treated as
 * definitive. Everything else is UNKNOWN and must be reconciled with sync.
 */
object ArkSendFailurePolicy {
    enum class Kind { DEFINITIVE, UNKNOWN }

    fun classify(message: String): Kind {
        val text = message.trim().lowercase()
        if (text.isBlank()) return Kind.UNKNOWN
        val definitive =
            listOf(
                "insufficient",
                "insufficient money available",
                "could not find enough suitable vtxos",
                "selected inputs don't cover",
                "invalid address",
                "invalid invoice",
                "unsupported destination",
                "unsupported address",
                "amount required",
                "enter amount",
                "no route",
                "invoice expired",
                "expired invoice",
                "unknown delivery",
                "different server",
                "testnet",
                "not enough funds",
                "dust",
            ).any { text.contains(it) }
        return if (definitive) Kind.DEFINITIVE else Kind.UNKNOWN
    }

    fun isDefinitive(message: String): Boolean = classify(message) == Kind.DEFINITIVE

    /**
     * Bark input-selection failure from its pay path ("Insufficient money
     * available. Needed … but … is available", wrapped in "Could not find
     * enough suitable VTXOs …"). Thrown before any checkpoint/movement is
     * created, so the send definitely never dispatched.
     */
    fun isInsufficientSelection(message: String): Boolean {
        val text = message.trim().lowercase()
        return text.contains("insufficient money available") ||
            text.contains("could not find enough suitable vtxos") ||
            text.contains("selected inputs don't cover")
    }

    /**
     * Preview affordability for a Bark fee estimate. Bark's send estimates
     * return an empty `vtxosSpent` when their own input selection failed
     * (falling back to a worst-case fee), so gross-vs-spendable arithmetic
     * alone can pass while the pay call cannot select any inputs. Treat an
     * empty selection as unaffordable, like Spark's prepare-time check.
     */
    fun isUnaffordable(
        grossSats: Long,
        spendableSats: Long,
        selectedVtxoCount: Int,
    ): Boolean = grossSats > spendableSats || selectedVtxoCount <= 0
}
