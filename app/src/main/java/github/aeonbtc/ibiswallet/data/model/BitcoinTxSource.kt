package github.aeonbtc.ibiswallet.data.model

/** Persisted L1 transaction source tags (SecureStorage KEY_TX_SOURCE_*). */
object BitcoinTxSource {
    /** Liquid SideSwap chain swap (Ibis Swap screen). */
    const val CHAIN_SWAP = "CHAIN_SWAP"

    /** Center Swap control L1 leg (Liquid / Spark / Ark transfer). */
    const val CENTER_SWAP = "CENTER_SWAP"

    /** BIP77 Async Payjoin v2 transaction (sent or received). */
    const val PAYJOIN = "PAYJOIN"

    fun isSwapHistory(source: String?): Boolean {
        val normalized = source?.trim().orEmpty()
        return normalized.equals(CHAIN_SWAP, ignoreCase = true) ||
            normalized.equals(CENTER_SWAP, ignoreCase = true)
    }

    fun isPayjoin(source: String?): Boolean {
        val normalized = source?.trim().orEmpty()
        return normalized.equals(PAYJOIN, ignoreCase = true)
    }
}
