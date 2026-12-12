package github.aeonbtc.ibiswallet.util

/**
 * Decides how the import field normalizes typed or pasted text.
 *
 * Seed phrases are case-insensitive, so they are lowercased and abbreviated BIP39
 * words are expanded. Key material, output descriptors, and JSON exports are NOT:
 * Base58 is case-sensitive, so lowercasing an xpub silently corrupts it. `wsh(...)`
 * descriptors were falling through the seed branch and losing every uppercase
 * character, which produced truncated cosigner keys and an opaque BDK rejection.
 */
object ImportInputPolicy {
    private val EXTENDED_KEY_PREFIXES =
        listOf("xpub", "ypub", "zpub", "upub", "xprv", "yprv", "zprv")

    private val DESCRIPTOR_PREFIXES =
        listOf("pkh(", "wpkh(", "sh(", "wsh(", "tr(", "multi(", "sortedmulti(", "ct(")

    /** True when [text] must keep its exact case (keys, descriptors, JSON exports). */
    fun preservesCase(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) return true
        val lower = trimmed.lowercase()
        if (EXTENDED_KEY_PREFIXES.any { lower.startsWith(it) }) return true
        if (DESCRIPTOR_PREFIXES.any { lower.startsWith(it) }) return true
        if (lower.contains("multi(")) return true
        // Any key material anywhere in the text (descriptor bodies, multi-line pairs).
        return EXTENDED_KEY_PREFIXES.any { lower.contains(it) }
    }
}
