package github.aeonbtc.ibiswallet.util

/**
 * Mainnet WIF private key decoding. Kept separate from message signing because
 * signing no longer uses the BIP137 path, but WIF wallets still need the raw
 * key for BIP322 proofs and address matching.
 */
object WifKey {
    data class Decoded(
        val privateKeyBytes: ByteArray,
        val compressed: Boolean,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Decoded) return false
            return privateKeyBytes.contentEquals(other.privateKeyBytes) &&
                compressed == other.compressed
        }

        override fun hashCode(): Int =
            31 * privateKeyBytes.contentHashCode() + compressed.hashCode()
    }

    fun decode(wif: String): Decoded {
        val decoded = BitcoinUtils.Base58.decodeChecked(wif.trim())
        require(decoded.isNotEmpty() && decoded[0].toInt() and 0xFF == 0x80) { "Invalid WIF network" }
        return when (decoded.size) {
            33 -> Decoded(privateKeyBytes = decoded.copyOfRange(1, 33), compressed = false)
            34 -> {
                require(decoded[33] == 0x01.toByte()) { "Invalid compressed WIF marker" }
                Decoded(privateKeyBytes = decoded.copyOfRange(1, 33), compressed = true)
            }
            else -> throw IllegalArgumentException("Invalid WIF length")
        }
    }
}
