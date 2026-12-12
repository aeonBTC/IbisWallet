package github.aeonbtc.ibiswallet.data.lightning

/**
 * Decode a hex string to bytes, accepting an optional `0x` prefix.
 *
 * NIP-44 and the NWC client each carried an identical private copy of this. The BBQr
 * decoder keeps its own stricter variant, which rejects invalid digits and does not
 * accept a prefix, so the two are intentionally not the same function.
 */
internal fun hexToBytes(hex: String): ByteArray {
    val clean = hex.removePrefix("0x")
    require(clean.length % 2 == 0)
    return ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}
