package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.MultisigScriptType

/**
 * Single supported Taproot multisig policy shape:
 * `tr(NUMS,multi_a(M,keys...))`.
 *
 * The internal key is the BIP-341 "nothing up my sleeve" point used by the
 * BIP-387 test vectors, so the key path is provably unspendable and the
 * tapscript quorum is the only way to move funds. There is no script tree.
 */
object TaprootMultisigPolicy {
    /** BIP-341 NUMS point (x-only) - never spendable by a known private key. */
    const val NUMS_INTERNAL_KEY: String =
        "50929b74c1a04954b78b4b6035e97a5e078a5a0f28ec96d547bfee9ace803ac0"

    /**
     * `multi_a` / `sortedmulti_a` function name for [scriptType]. Taproot always
     * uses `multi_a`: the pinned Miniscript cannot parse `sortedmulti_a`, so the
     * config's `isSorted` flag must not decide the function.
     */
    fun multisigFunction(sorted: Boolean, scriptType: MultisigScriptType): String =
        if (scriptType == MultisigScriptType.P2TR) {
            "multi_a"
        } else {
            if (sorted) "sortedmulti" else "multi"
        }

    /** Wrap an inner multisig expression in the descriptor for [scriptType]. */
    fun wrap(inner: String, scriptType: MultisigScriptType): String =
        when (scriptType) {
            MultisigScriptType.P2WSH -> "wsh($inner)"
            MultisigScriptType.P2SH_P2WSH -> "sh(wsh($inner))"
            MultisigScriptType.P2SH -> "sh($inner)"
            MultisigScriptType.P2TR -> "tr($NUMS_INTERNAL_KEY,$inner)"
        }

    /**
     * True when [descriptor] is exactly the supported single-leaf shape: the
     * NUMS internal key followed by one `multi_a` expression, no tree braces,
     * no wrappers, no trailing data. Checksum is ignored. Never throws.
     */
    fun isSupportedDescriptor(descriptor: String): Boolean =
        runCatching {
            val trimmed = BitcoinUtils.stripDescriptorChecksum(descriptor).trim().lowercase()
            if (!trimmed.startsWith("tr($NUMS_INTERNAL_KEY,")) return false
            if (trimmed.contains('{') || trimmed.contains('}')) return false
            if (trimmed.count { it == '(' } != trimmed.count { it == ')' }) return false
            val body = trimmed.removePrefix("tr($NUMS_INTERNAL_KEY,").removeSuffix(")")
            if (!body.startsWith("multi_a(")) return false
            // Exactly one multi_a, and its closing paren must end the body.
            if (body.indexOf("multi_a(") != body.lastIndexOf("multi_a(")) return false
            var depth = 0
            var end = -1
            for (index in body.indices) {
                when (body[index]) {
                    '(' -> depth++
                    ')' -> {
                        depth--
                        if (depth == 0) {
                            end = index
                            break
                        }
                    }
                }
            }
            end == body.length - 1
        }.getOrDefault(false)

    /**
     * Serialized input weight in weight units for a Tapscript `multi_a` spend:
     * the witness stack (M signatures, N-M empty placeholders), the leaf
     * script, its control block, and the 41 non-witness bytes. Mirrors the
     * script `multi_a` emits. Signatures are counted at 65 bytes plus the
     * sighash byte, so the estimate never under-pays.
     */
    fun inputWeightWU(
        threshold: Int,
        totalCosigners: Int,
    ): Long {
        val m = threshold.coerceIn(1, totalCosigners)
        val n = totalCosigners.coerceAtLeast(1)
        // Per key: OP_PUSHBYTES_33 + 33-byte key (34) + OP_CHECKSIG for the
        // first key / OP_CHECKSIGADD for the rest (1) = 35 per key, then the
        // threshold opcode and OP_NUMEQUAL.
        val scriptLength = n * 35 + thresholdOpcodeLength(m) + 1
        // Witness stack: item count, M signature items (length prefix + 65-byte
        // sig), N-M empty placeholders (length prefix only), script item, and
        // the control block item. The supported shape is a single-leaf tree
        // (depth 0), so the control block is 1 byte: length prefix + 1.
        val witnessBytes =
            1 + m * 66 + (n - m) + compactSizeLength(scriptLength) + scriptLength + 2
        val nonWitnessBytes = 36 + 1 + 4
        return nonWitnessBytes * 4L + witnessBytes.toLong()
    }

    /** OP_1..OP_16 are one byte; larger thresholds push a number. */
    private fun thresholdOpcodeLength(threshold: Int): Int = if (threshold <= 16) 1 else 2

    private fun compactSizeLength(value: Int): Int =
        when {
            value < 253 -> 1
            value <= 0xffff -> 3
            else -> 5
        }
}
