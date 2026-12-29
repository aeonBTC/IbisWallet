package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.AddressType
import github.aeonbtc.ibiswallet.data.model.WalletNetwork
import kotlin.math.roundToLong

/**
 * Pure-logic Bitcoin utility functions extracted from WalletRepository
 * for testability. These functions handle address validation, key format
 * detection, Base58 encoding, and key conversion - all critical paths
 * where a bug could cause fund loss.
 *
 * No Android dependencies. No BDK dependencies. Pure Kotlin + JDK crypto.
 */
object BitcoinUtils {
    const val UNSUPPORTED_NON_MAINNET_MESSAGE =
        "Only Bitcoin mainnet is supported."
    const val UNSUPPORTED_NON_MAINNET_LIQUID_MESSAGE =
        "Only Liquid mainnet is supported."

    // Liquid mainnet params (elements AddressParams::LIQUID):
    // bech32 ex (unconfidential) / lq (confidential), base58 57/39/12.
    // Testnet is tex/tlq (36/19/23), regtest/elements is ert/el (235/75/4).
    private val LIQUID_MAINNET_BECH32_PREFIXES = listOf("ex1", "lq1")
    private val LIQUID_NON_MAINNET_BECH32_PREFIXES = listOf("tex1", "tlq1", "ert1", "el1")
    private val LIQUID_MAINNET_VERSION_BYTES = setOf(57, 39, 12)
    private val LIQUID_NON_MAINNET_VERSION_BYTES = setOf(36, 19, 23, 235, 75, 4)

    private const val BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private val supportedDescriptorPrefixes =
        listOf("pkh(", "wpkh(", "sh(wpkh(", "tr(", "wsh(", "sh(wsh(")
    private val liquidDescriptorBranchRegex = Regex("""/([01])/\*(\)+)$""")

    fun parseSupportedAddressType(
        rawAddressType: String?,
        default: AddressType = AddressType.SEGWIT,
    ): AddressType {
        val normalized = rawAddressType?.trim()?.uppercase()
        return when (normalized) {
            null, "" -> default
            AddressType.LEGACY.name -> AddressType.LEGACY
            AddressType.SEGWIT.name -> AddressType.SEGWIT
            AddressType.NESTED_SEGWIT.name -> AddressType.NESTED_SEGWIT
            AddressType.TAPROOT.name -> AddressType.TAPROOT
            else -> throw IllegalArgumentException("Unsupported address type - $rawAddressType")
        }
    }

    fun parseSupportedWalletNetwork(
        rawNetwork: String?,
        default: WalletNetwork = WalletNetwork.BITCOIN,
    ): WalletNetwork {
        val normalized = rawNetwork?.trim()?.uppercase()
        return when (normalized) {
            null, "" -> default
            WalletNetwork.BITCOIN.name -> WalletNetwork.BITCOIN
            "TESTNET", "SIGNET", "REGTEST" -> throw IllegalArgumentException(UNSUPPORTED_NON_MAINNET_MESSAGE)
            else -> throw IllegalArgumentException("Unsupported wallet network - $rawNetwork")
        }
    }

    fun unsupportedNonMainnetReason(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null

        val lowered = trimmed.lowercase()
        return when {
            lowered.contains("\"network\":\"testnet\"") ||
                lowered.contains("\"network\": \"testnet\"") ||
                lowered.contains("\"network\":\"signet\"") ||
                lowered.contains("\"network\": \"signet\"") ||
                lowered.contains("\"network\":\"regtest\"") ||
                lowered.contains("\"network\": \"regtest\"") ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            // SLIP-132 testnet versions (tpub/vpub = BIP44/84 single-sig,
            // upub = BIP49 nested SegWit, Upub/Vpub = multisig). Checked
            // case-insensitively so upper-case exports cannot slip through.
            lowered.startsWith("tpub") || lowered.startsWith("vpub") ||
                lowered.startsWith("upub") || lowered.startsWith("tprv") ||
                lowered.startsWith("uprv") ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            trimmed.startsWith("[") &&
                trimmed.contains("]") &&
                trimmed.substringAfter("]").lowercase().let {
                    it.startsWith("tpub") || it.startsWith("vpub") ||
                        it.startsWith("upub") || it.startsWith("tprv") ||
                        it.startsWith("uprv")
                } ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            lowered.startsWith("bitcoin:tb1") ||
                lowered.startsWith("bitcoin:m") ||
                lowered.startsWith("bitcoin:n") ||
                lowered.startsWith("bitcoin:2") ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            trimmed.startsWith("tb1q") || trimmed.startsWith("tb1p") ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            isLikelyTestnetBase58Address(trimmed) ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            isLikelyTestnetWif(trimmed) ->
                UNSUPPORTED_NON_MAINNET_MESSAGE
            else -> null
        }
    }

    private fun isLikelyTestnetBase58Address(input: String): Boolean {
        if (!input.startsWith("m") && !input.startsWith("n") && !input.startsWith("2")) {
            return false
        }
        return input.length in 26..35 && input.all { it in BASE58_ALPHABET }
    }

    private fun isLikelyTestnetWif(input: String): Boolean {
        if (!input.startsWith("c") && !input.startsWith("9")) {
            return false
        }
        return input.length in 51..52 && input.all { it in BASE58_ALPHABET }
    }

    /**
     * True only for Liquid mainnet addresses - bech32 ex1/lq1 or
     * Base58Check with version byte 57/39/12. Everything else
     * (including testnet tex1/tlq1 and regtest ert1/el1) returns false
     * so cross-network drains can never be built.
     */
    fun isLiquidMainnetAddress(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        val lowered = trimmed.lowercase()
        if (LIQUID_MAINNET_BECH32_PREFIXES.any { lowered.startsWith(it) }) return true
        if (LIQUID_NON_MAINNET_BECH32_PREFIXES.any { lowered.startsWith(it) }) return false
        return runCatching {
            val decoded = Base58.decodeChecked(trimmed)
            if (decoded.isEmpty()) false else {
                val version = decoded[0].toUByte().toInt()
                version in LIQUID_MAINNET_VERSION_BYTES
            }
        }.getOrDefault(false)
    }

    /**
     * Explicit reject reason for cross-network Liquid input, mirroring
     * [unsupportedNonMainnetReason] on the Bitcoin side. Handles
     * liquid:/liquidnetwork - URIs plus bare testnet/regtest addresses.
     */
    fun unsupportedNonMainnetLiquidReason(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null
        val lowered = trimmed.lowercase()
        if (lowered.startsWith("liquid:") || lowered.startsWith("liquidnetwork:")) {
            val address = trimmed.substringAfter(':').substringBefore('?').trim()
            if (address.isBlank()) return null
            if (isLiquidMainnetAddress(address)) return null
            return UNSUPPORTED_NON_MAINNET_LIQUID_MESSAGE
        }
        if (LIQUID_NON_MAINNET_BECH32_PREFIXES.any { lowered.startsWith(it) }) {
            return UNSUPPORTED_NON_MAINNET_LIQUID_MESSAGE
        }
        return runCatching {
            val decoded = Base58.decodeChecked(trimmed)
            if (decoded.isEmpty()) null else {
                val version = decoded[0].toUByte().toInt()
                if (version in LIQUID_NON_MAINNET_VERSION_BYTES) {
                    UNSUPPORTED_NON_MAINNET_LIQUID_MESSAGE
                } else {
                    null
                }
            }
        }.getOrDefault(null)
    }


    // ── Address Type Detection ───────────────────────────────────────

    /**
     * Detect the address type from a Bitcoin mainnet address string.
     */
    fun detectAddressType(address: String): AddressType? {
        val trimmed = address.trim()
        return when {
            trimmed.startsWith("1") -> AddressType.LEGACY
            trimmed.startsWith("3") -> AddressType.NESTED_SEGWIT
            trimmed.startsWith("bc1q") -> AddressType.SEGWIT
            trimmed.startsWith("bc1p") -> AddressType.TAPROOT
            else -> null
        }
    }

    /**
     * Detect the address type from a supported output descriptor string.
     */
    fun detectDescriptorAddressType(descriptor: String): AddressType? {
        val trimmed = stripDescriptorChecksum(descriptor).trim().lowercase()
        return when {
            trimmed.startsWith("pkh(") -> AddressType.LEGACY
            trimmed.startsWith("wpkh(") -> AddressType.SEGWIT
            trimmed.startsWith("sh(wpkh(") -> AddressType.NESTED_SEGWIT
            trimmed.startsWith("wsh(") || trimmed.startsWith("sh(wsh(") -> AddressType.SEGWIT
            trimmed.startsWith("tr(") -> AddressType.TAPROOT
            else -> null
        }
    }

    // ── Watch-Only Detection ─────────────────────────────────────────

    /**
     * Check if input string represents a watch-only key material.
     * Supports:
     * - Bare xpub/zpub
     * - Origin-prefixed - "[fingerprint/path]xpub..."
     * - Full output descriptors - wpkh([fingerprint/path]xpub.../0/wildcard)
     */
    fun isWatchOnlyInput(input: String): Boolean {
        val trimmed = input.trim()

        if (unsupportedNonMainnetReason(trimmed) != null) {
            return false
        }

        // Bare xpub/zpub/ypub
        if (trimmed.startsWith("xpub") ||
            trimmed.startsWith("zpub") ||
            trimmed.startsWith("ypub")
        ) {
            return true
        }

        // Origin-prefixed - [fingerprint/path]xpub
        if (trimmed.startsWith("[") && trimmed.contains("]")) {
            val afterBracket = trimmed.substringAfter("]")
            if (afterBracket.startsWith("xpub") ||
                afterBracket.startsWith("zpub") ||
                afterBracket.startsWith("ypub")
            ) {
                return true
            }
        }

        // Full output descriptor with public key
        if (supportedDescriptorPrefixes.any { trimmed.lowercase().startsWith(it) }) {
            val hasPublicKey =
                trimmed.contains("xpub") || trimmed.contains("zpub") ||
                    trimmed.contains("ypub")
            val hasPrivateKey = trimmed.contains("xprv") || trimmed.contains("zprv") ||
                trimmed.contains("yprv")
            return hasPublicKey && !hasPrivateKey
        }

        return false
    }

    // ── WIF Private Key Validation ───────────────────────────────────

    /**
     * Check if input string is a WIF (Wallet Import Format) private key.
     * Mainnet - starts with 'K' or 'L' (compressed, 52 chars) or '5' (uncompressed, 51 chars)
     * Validates via Base58Check decode - version byte 0x80 (mainnet).
     */
    fun isWifPrivateKey(input: String): Boolean {
        val trimmed = input.trim()
        val couldBeWif =
            (trimmed.length == 52 && (trimmed[0] == 'K' || trimmed[0] == 'L')) ||
                (trimmed.length == 51 && trimmed[0] == '5')
        if (!couldBeWif) return false

        return try {
            val decoded = Base58.decodeChecked(trimmed)
            val version = decoded[0].toInt() and 0xFF
            val validVersion = version == 0x80
            val validLength = decoded.size == 34 || decoded.size == 33
            validVersion && validLength
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Check if a WIF key is compressed (K/L prefix, 52 chars).
     */
    fun isWifCompressed(wif: String): Boolean {
        val trimmed = wif.trim()
        return trimmed.length == 52 && (trimmed[0] == 'K' || trimmed[0] == 'L')
    }

    // ── Fingerprint Extraction ───────────────────────────────────────

    /**
     * Extract master fingerprint from key material string.
     * Parses "[fingerprint/...]xpub" and "wpkh([fingerprint/...]xpub/0/wildcard)" formats.
     * Returns null if no fingerprint found.
     */
    fun extractFingerprint(keyMaterial: String): String? {
        val pattern = """\[([a-fA-F0-9]{8})/""".toRegex()
        return pattern.find(keyMaterial.trim())?.groupValues?.get(1)?.lowercase()
    }

    // ── Key Origin Parsing ───────────────────────────────────────────

    /**
     * Parsed key origin info from an extended key string.
     */
    data class KeyOriginInfo(
        val bareKey: String,
        val fingerprint: String?,
        val derivationPath: String?,
    )

    /**
     * Parse key origin info from "[fingerprint/path]xpub..." format.
     * Returns the bare key and any origin info found.
     * Handles both ' and h notation for hardened derivation.
     */
    fun parseKeyOrigin(input: String): KeyOriginInfo {
        val originPattern = """\[([a-fA-F0-9]{8})/([^]]+)](.+)""".toRegex()
        val match = originPattern.find(input.trim())

        return if (match != null) {
            val fingerprint = match.groupValues[1].lowercase()
            val path =
                match.groupValues[2]
                    .replace("H", "'")
                    .replace("h", "'")
            val bareKey = match.groupValues[3]
            KeyOriginInfo(bareKey, fingerprint, path)
        } else {
            KeyOriginInfo(input.trim(), null, null)
        }
    }

    // ── Extended Key Conversion ──────────────────────────────────────

    /**
     * Convert zpub to xpub via Base58Check re-encode.
     * xpub passes through unchanged.
     *
     * Version byte mappings:
     * - xpub - 0x0488B21E (mainnet)
     * - zpub - 0x04B24746 (mainnet BIP84)
     */
    fun convertToXpub(extendedKey: String): String {
        unsupportedNonMainnetReason(extendedKey)?.let { throw IllegalArgumentException(it) }

        if (extendedKey.startsWith("xpub")) {
            return extendedKey
        }

        val decoded = Base58.decodeChecked(extendedKey)

        val targetVersion = byteArrayOf(0x04, 0x88.toByte(), 0xB2.toByte(), 0x1E) // xpub

        val newData = targetVersion + decoded.sliceArray(4 until decoded.size)
        return Base58.encodeChecked(newData)
    }

    /**
     * Convert an extended private key (zprv) to xprv via Base58Check re-encode.
     * xprv passes through unchanged.
     */
    fun convertToXprv(extendedKey: String): String {
        unsupportedNonMainnetReason(extendedKey)?.let { throw IllegalArgumentException(it) }
        if (extendedKey.startsWith("xprv")) {
            return extendedKey
        }
        val decoded = Base58.decodeChecked(extendedKey)
        val targetVersion = byteArrayOf(0x04, 0x88.toByte(), 0xAD.toByte(), 0xE4.toByte()) // xprv
        val newData = targetVersion + decoded.sliceArray(4 until decoded.size)
        return Base58.encodeChecked(newData)
    }

    /**
     * True for bare or origin-prefixed xprv/zprv, or descriptors that embed them.
     * Used to classify imports/backups as spend-capable rather than watch-only.
     */
    fun isExtendedPrivateKeyMaterial(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.contains('(')) {
            return trimmed.contains("xprv") || trimmed.contains("zprv") || trimmed.contains("yprv")
        }
        val bare =
            if (trimmed.startsWith("[")) {
                trimmed.substringAfter(']', missingDelimiterValue = trimmed)
            } else {
                trimmed
            }.substringBefore('/')
        return bare.startsWith("xprv") || bare.startsWith("zprv") || bare.startsWith("yprv")
    }

    // ── Base58 Encoding/Decoding ─────────────────────────────────────

    /**
     * Base58 encoding/decoding with checksum support.
     * Used for Bitcoin address and extended key serialization.
     */
    object Base58 {
        private const val ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
        private val INDEXES =
            IntArray(128) { -1 }.also { arr ->
                ALPHABET.forEachIndexed { i, c -> arr[c.code] = i }
            }

        /**
         * Decode a Base58Check string, verifying the 4-byte checksum.
         * Returns the payload (without checksum).
         * @throws IllegalArgumentException if checksum is invalid
         */
        fun decodeChecked(input: String): ByteArray {
            val decoded = decode(input)
            val data = decoded.sliceArray(0 until decoded.size - 4)
            val checksum = decoded.sliceArray(decoded.size - 4 until decoded.size)
            val hash = sha256(sha256(data))
            val expectedChecksum = hash.sliceArray(0 until 4)
            require(checksum.contentEquals(expectedChecksum)) { "Invalid checksum" }
            return data
        }

        /**
         * Encode data with a 4-byte double-SHA256 checksum appended.
         */
        fun encodeChecked(data: ByteArray): String {
            val hash = sha256(sha256(data))
            val checksum = hash.sliceArray(0 until 4)
            return encode(data + checksum)
        }

        /**
         * Raw Base58 decode (no checksum verification).
         */
        fun decode(input: String): ByteArray {
            if (input.isEmpty()) return ByteArray(0)

            var bi = java.math.BigInteger.ZERO
            for (c in input) {
                val digit = INDEXES[c.code]
                require(digit >= 0) { "Invalid Base58 character - $c" }
                bi = bi.multiply(java.math.BigInteger.valueOf(58))
                    .add(java.math.BigInteger.valueOf(digit.toLong()))
            }

            val bytes = bi.toByteArray()
            val stripSign = bytes.isNotEmpty() && bytes[0] == 0.toByte() && bytes.size > 1
            val stripped = if (stripSign) bytes.sliceArray(1 until bytes.size) else bytes

            var leadingZeros = 0
            for (c in input) {
                if (c == '1') leadingZeros++ else break
            }

            return ByteArray(leadingZeros) + stripped
        }

        /**
         * Raw Base58 encode (no checksum).
         */
        fun encode(input: ByteArray): String {
            if (input.isEmpty()) return ""

            var leadingZeros = 0
            for (b in input) {
                if (b == 0.toByte()) leadingZeros++ else break
            }

            var bi = java.math.BigInteger(1, input)
            val sb = StringBuilder()

            while (bi > java.math.BigInteger.ZERO) {
                val (quotient, remainder) = bi.divideAndRemainder(java.math.BigInteger.valueOf(58))
                sb.append(ALPHABET[remainder.toInt()])
                bi = quotient
            }

            repeat(leadingZeros) { sb.append('1') }

            return sb.reverse().toString()
        }

        fun sha256(data: ByteArray): ByteArray {
            return java.security.MessageDigest.getInstance("SHA-256").digest(data)
        }
    }

    // ── Fee Rate Conversion ──────────────────────────────────────────

    /**
     * Convert a sat/vB fee rate (potentially fractional, e.g. 0.5) to sat/kWU.
     * 1 sat/vB = 250 sat/kWU, so 0.8 sat/vB = 200 sat/kWU.
     * Result is clamped to at least 1 (minimum relay fee).
     */
    fun feeRateToSatPerKwu(satPerVb: Double): ULong {
        // Fail closed on non-finite / out-of-range rates - NaN must not become 1,
        // Inf must not become Long.MAX. Clamp to relay minimum .. max policy.
        if (!satPerVb.isFinite() || satPerVb <= 0.0) return 1UL
        if (satPerVb > MAX_FEE_RATE_SAT_VB) return (MAX_FEE_RATE_SAT_VB * 250.0).roundToLong().toULong()
        return kotlin.math.round(satPerVb * 250.0)
            .toLong()
            .coerceAtLeast(1L)
            .toULong()
    }

    /**
     * Compute exact fee in sats from a target rate (sat/vB) and measured vsize.
     * Uses round() so the effective rate (fee/vsize) is centered on the target
     * rather than always above it. Max error is +/-0.5/vsize sat/vB.
     * Returns null if vsize <= 0 or resulting fee <= 0.
     */
    fun computeExactFeeSats(targetSatPerVb: Double, vsize: Double): ULong? {
        if (!targetSatPerVb.isFinite() || !vsize.isFinite()) return null
        if (vsize <= 0.0 || vsize > 1_000_000.0) return null
        if (targetSatPerVb <= 0.0 || targetSatPerVb > MAX_FEE_RATE_SAT_VB) return null
        val exactFee = kotlin.math.round(targetSatPerVb * vsize).toLong()
        return if (exactFee > 0) exactFee.toULong() else null
    }

    /**
     * Upper fee bound for the fail-closed broadcast guard.
     *
     * The intended child fee is `max(targetFee + feeOffset, relayFloor)` - a
     * CPFP parent that already overpays makes the package offset negative, but
     * the child must still pay at least 1 sat/vB for its own vsize. The cap is
     * 10x that intended package fee. Clamping **after** applying a negative
     * offset is essential - clamping the raw offset to 1 sat would cap CPFP at
     * 10 sats and reject every valid child.
     */
    fun packageFeeCapSats(
        intendedFeeSats: Long,
        feeOffsetSats: Long,
        vsize: Double,
    ): Long {
        val relayFloor = kotlin.math.ceil(vsize.coerceAtLeast(1.0)).toLong().coerceAtLeast(1L)
        val intendedPackageFee = (intendedFeeSats + feeOffsetSats).coerceAtLeast(relayFloor)
        return intendedPackageFee.coerceAtLeast(1L) * 10L
    }

    // ── Script Hash ──────────────────────────────────────────────────

    /**
     * Compute an Electrum-style script hash from raw scriptPubKey bytes.
     * Electrum uses reversed SHA-256 of the scriptPubKey as the "script hash".
     */
    fun computeScriptHash(scriptBytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(scriptBytes)
        return hash.reversedArray().joinToString("") { "%02x".format(it) }
    }

    /**
     * Sanitize externally-supplied label/memo text for display - replaces control
     * characters (including newlines) with spaces and collapses whitespace so a
     * crafted label (BIP21 URI, BIP329 import, backup, invoice memo) can't
     * inject line breaks or control sequences into the UI.
     */
    fun sanitizeExternalLabel(raw: String?): String? {
        val cleaned =
            raw
                ?.map { if (it.isISOControl()) ' ' else it }
                ?.joinToString("")
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
        return cleaned?.takeIf { it.isNotEmpty() }
    }

    // ── Descriptor String Building ───────────────────────────────────

    /**
     * Build a descriptor key expression with origin info.
     * Produces - [fingerprint/path]xpub
     * Uses "00000000" as fallback fingerprint when none is provided
     * (lenient signers derive the key and compare pubkeys; strict ones
     * need the real master fingerprint to match it to their own key).
     */
    fun buildKeyWithOrigin(
        xpubKey: String,
        fingerprint: String?,
        derivationPath: String?,
        addressType: AddressType,
    ): String {
        val effectiveFingerprint = fingerprint ?: "00000000"
        val path = derivationPath ?: addressType.accountPath
        return if (path.isEmpty()) {
            "[$effectiveFingerprint]$xpubKey"
        } else {
            "[$effectiveFingerprint/$path]$xpubKey"
        }
    }

    /**
     * Wrap a key expression in the appropriate descriptor function for the given address type.
     * Returns a pair of (external descriptor string, internal descriptor string).
     */
    fun buildDescriptorStrings(
        keyWithOrigin: String,
        addressType: AddressType,
    ): Pair<String, String> {
        return when (addressType) {
            AddressType.LEGACY -> Pair(
                "pkh($keyWithOrigin/0/*)",
                "pkh($keyWithOrigin/1/*)",
            )
            AddressType.SEGWIT -> Pair(
                "wpkh($keyWithOrigin/0/*)",
                "wpkh($keyWithOrigin/1/*)",
            )
            AddressType.NESTED_SEGWIT -> Pair(
                "sh(wpkh($keyWithOrigin/0/*))",
                "sh(wpkh($keyWithOrigin/1/*))",
            )
            AddressType.TAPROOT -> Pair(
                "tr($keyWithOrigin/0/*)",
                "tr($keyWithOrigin/1/*)",
            )
        }
    }

    // ── Descriptor Parsing ───────────────────────────────────────────

    /**
     * Strip checksum suffix from a descriptor string.
     * e.g. "wpkh(...)#abcdef12" -> "wpkh(...)"
     */
    fun stripDescriptorChecksum(descriptor: String): String {
        val trimmed = descriptor.trim()
        val checksumSuffix = trimmed.substringAfterLast('#', "")
        return trimmed.removeSuffix("#$checksumSuffix").trim()
    }

    /**
     * Normalize Liquid watch-only descriptor input into a single descriptor string.
     *
     * Supports:
     * - A single combined `ct(...)` descriptor, with or without checksum
     * - A two-line external/internal pair such as Green exports
     *
     * Returns a checksum-free descriptor string, canonicalized to `<0;1>` for pairs.
     */
    fun normalizeLiquidDescriptorInput(input: String): String? {
        val descriptors =
            input.lineSequence()
                .map(::stripDescriptorChecksum)
                .map(String::trim)
                .filter(String::isNotBlank)
                .toList()

        if (descriptors.isEmpty()) return null
        if (descriptors.size == 1) {
            val descriptor = descriptors.single()
            return descriptor.takeIf(::isLiquidCtDescriptor)
        }
        if (descriptors.size != 2) return null

        return combineLiquidDescriptorPair(descriptors[0], descriptors[1])
    }

    /**
     * Combine a Green-style external/change Liquid descriptor pair into a single
     * BIP389-style multipath descriptor.
     */
    fun combineLiquidDescriptorPair(firstDescriptor: String, secondDescriptor: String): String? {
        val first = stripDescriptorChecksum(firstDescriptor)
        val second = stripDescriptorChecksum(secondDescriptor)
        if (!isLiquidCtDescriptor(first) || !isLiquidCtDescriptor(second)) return null

        val firstMatch = liquidDescriptorBranchRegex.find(first) ?: return null
        val secondMatch = liquidDescriptorBranchRegex.find(second) ?: return null
        val firstBranch = firstMatch.groupValues[1]
        val secondBranch = secondMatch.groupValues[1]
        if (firstBranch == secondBranch) return null

        val firstShape = first.replaceRange(firstMatch.range, "/<?>/*${firstMatch.groupValues[2]}")
        val secondShape = second.replaceRange(secondMatch.range, "/<?>/*${secondMatch.groupValues[2]}")
        if (firstShape != secondShape) return null

        val externalDescriptor = if (firstBranch == "0") first else second
        val externalMatch = if (firstBranch == "0") firstMatch else secondMatch
        return externalDescriptor.replaceRange(externalMatch.range, "/<0;1>/*${externalMatch.groupValues[2]}")
    }

    /**
     * Expand a stored Liquid CT descriptor into the dual external/internal descriptor format
     * used by wallets like Blockstream Green for display/export purposes.
     *
     * If the descriptor is already a single-branch CT descriptor, it is returned unchanged.
     * Multipath `<0;1>` and `<1;0>` descriptors are expanded into two lines.
     */
    fun formatLiquidDescriptorForDisplay(descriptor: String): String {
        val trimmed = stripDescriptorChecksum(descriptor)
        if (!isLiquidCtDescriptor(trimmed)) return descriptor.trim()

        return when {
            trimmed.contains("<0;1>") ->
                listOf(
                    trimmed.replace("<0;1>", "0"),
                    trimmed.replace("<0;1>", "1"),
                ).joinToString("\n")
            trimmed.contains("<1;0>") ->
                listOf(
                    trimmed.replace("<1;0>", "0"),
                    trimmed.replace("<1;0>", "1"),
                ).joinToString("\n")
            else -> trimmed
        }
    }

    private fun isLiquidCtDescriptor(descriptor: String): Boolean {
        val trimmed = descriptor.trim()
        return trimmed.lowercase().startsWith("ct(") && trimmed.endsWith(")")
    }

    /**
     * Check if a descriptor string is a full output descriptor
     * (starts with pkh(, wpkh(, or tr().
     */
    fun isFullDescriptor(input: String): Boolean {
        return supportedDescriptorPrefixes.any { input.trim().lowercase().startsWith(it) }
    }

    /**
     * Check if a descriptor contains BIP 389 multipath syntax (<0;1> or <1;0>).
     */
    fun isBip389Multipath(descriptor: String): Boolean {
        return descriptor.contains("<0;1>") || descriptor.contains("<1;0>")
    }

    /**
     * Determine if a BIP 389 multipath descriptor has reversed ordering (<1;0>).
     */
    fun isBip389Reversed(descriptor: String): Boolean {
        return descriptor.contains("<1;0>")
    }

    /**
     * Derive external/internal descriptor strings from a single full descriptor.
     * Handles:
     * - Descriptors with /0/wildcard) -> external; /1/wildcard) for internal
     * - Descriptors with /1/wildcard) -> internal; /0/wildcard) for external
     * - Descriptors with no child path -> appends /0/wildcard and /1/wildcard
     *
     * Returns pair of (external string, internal string).
     */
    fun deriveDescriptorPair(descriptor: String): Pair<String, String> {
        val trimmed = stripDescriptorChecksum(descriptor)

        return if (trimmed.contains("/0/*)")) {
            Pair(trimmed, trimmed.replace("/0/*)", "/1/*)"))
        } else if (trimmed.contains("/1/*)")) {
            Pair(trimmed.replace("/1/*)", "/0/*)"), trimmed)
        } else {
            // No child path specified - add /0/* and /1/*
            val base = trimmed.trimEnd(')')
            val closingParens = ")".repeat(trimmed.length - trimmed.trimEnd(')').length)
            Pair("$base/0/*$closingParens", "$base/1/*$closingParens")
        }
    }

    // ── Weight Estimation (Fallback) ─────────────────────────────────

    /**
     * Input weight in weight units for each single-sig address type.
     * Derived from the serialized forms with a 72-byte signature
     * (DER + sighash byte), matching bitcoinops.org/en/tools/calc-size/:
     * P2PKH 148 vB, P2WPKH 272 WU, P2SH-P2WPKH 368 WU (65 non-witness
     * bytes = 260 WU + the same 108 WU witness as P2WPKH), P2TR 230 WU.
     * The P2SH-P2WPKH value was previously 364 WU, which is below the
     * minimum possible serialized weight (367 WU with a 71-byte sig).
     */
    fun inputWeightWU(addressType: AddressType): Long {
        return when (addressType) {
            AddressType.LEGACY -> 592L
            AddressType.SEGWIT -> 272L
            AddressType.NESTED_SEGWIT -> 368L
            AddressType.TAPROOT -> 230L
        }
    }

    /** Serialized length of an OP_CHECKMULTISIG redeem/witness script for an M-of-N quorum. */
    private fun multisigScriptLength(threshold: Int, totalCosigners: Int): Int {
        fun opcodeLength(value: Int): Int = if (value in 1..16) 1 else 2
        return opcodeLength(threshold) + totalCosigners * 34 + opcodeLength(totalCosigners) + 1
    }

    /** Push-opcode prefix length for pushing [dataLength] bytes (OP_PUSHBYTES / PUSHDATA1/2/4). */
    private fun pushPrefixLength(dataLength: Int): Int =
        when {
            dataLength < 76 -> 1
            dataLength <= 0xFF -> 2
            dataLength <= 0xFFFF -> 3
            else -> 5
        }

    /**
     * Serialized input weight in weight units for a multisig spend, using
     * the same 72-byte signature assumption as [inputWeightWU] (73 WU per
     * signature item including its length prefix). Per-input weight only -
     * the transaction-level witness marker/flag is added by the caller.
     */
    fun multisigInputWeightWU(
        scriptType: github.aeonbtc.ibiswallet.data.model.MultisigScriptType,
        threshold: Int,
        totalCosigners: Int,
    ): Long {
        val n = totalCosigners.coerceAtLeast(1)
        val m = threshold.coerceIn(1, n)
        if (scriptType == github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2TR) {
            return TaprootMultisigPolicy.inputWeightWU(m, n)
        }
        val scriptLength = multisigScriptLength(m, n)
        // Witness stack: item count, empty CHECKMULTISIG placeholder, M signature items, script item.
        val witnessBytes = 1 + 1 + m * 73 + compactSizeLength(scriptLength) + scriptLength
        return when (scriptType) {
            github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2WSH ->
                // 41 non-witness bytes (36 outpoint + 1 script length + 0 scriptSig + 4 sequence).
                41L * 4L + witnessBytes

            github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2SH_P2WSH ->
                // 76 non-witness bytes (41 + 35-byte scriptSig pushing the 34-byte witness program).
                76L * 4L + witnessBytes

            github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2SH -> {
                // OP_0, M signature pushes, redeem-script push; all scriptSig bytes weigh 4x.
                val scriptSigLength = 1 + m * 73 + pushPrefixLength(scriptLength) + scriptLength
                (36 + compactSizeLength(scriptSigLength) + scriptSigLength + 4) * 4L
            }

            github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2TR ->
                error("Unreachable - P2TR multisig handled above")
        }
    }

    /**
     * Parse an OP_CHECKMULTISIG script (`OP_M <keys...> OP_N OP_CHECKMULTISIG`)
     * into its (threshold, totalCosigners) quorum. Returns null for any other shape.
     */
    fun parseMultisigScript(script: ByteArray): Pair<Int, Int>? {
        fun byteAt(index: Int): Int = script[index].toInt() and 0xFF
        if (script.size < 4) return null
        val mByte = byteAt(0)
        if (mByte !in 0x51..0x60) return null
        val m = mByte - 0x50
        var pos = 1
        var n = 0
        while (pos < script.size && byteAt(pos) == 0x21) {
            n++
            pos += 34
        }
        if (n == 0 || pos + 2 > script.size) return null
        val (nOpcodeBytes, expectedN) =
            if (n <= 16) {
                Pair(1, 0x50 + n)
            } else {
                if (pos + 2 >= script.size || byteAt(pos) != 0x01) return null
                Pair(2, byteAt(pos + 1))
            }
        if (expectedN != n) return null
        val checkSigPos = pos + nOpcodeBytes
        if (checkSigPos >= script.size || byteAt(checkSigPos) != 0xAE) return null
        if (checkSigPos + 1 != script.size) return null
        return m to n
    }

    private fun isWitnessProgram(script: ByteArray): Boolean {
        if (script.size != 22 && script.size != 34) return false
        val version = script[0].toInt() and 0xFF
        return version in 0x00..0x10
    }

    /** True when the output (or its P2SH redeem program) is a witness program. */
    fun hasWitnessForScript(scriptPubKey: ByteArray, redeemScript: ByteArray?): Boolean {
        if (isWitnessProgram(scriptPubKey)) return true
        val redeem = redeemScript ?: return false
        return scriptPubKey.size == 23 && isWitnessProgram(redeem)
    }

    /**
     * Estimated signed input weight (WU) for one input from its output
     * scriptPubKey plus any witness/redeem script carried by a PSBT.
     * Single-sig values match [inputWeightWU]; multisig scripts are parsed
     * for their quorum. Unknown shapes fall back to the P2WPKH weight.
     * A P2TR output is priced as a key-path spend (230 WU) - a tapscript
     * spend weighs more, so its preview rate is a lower bound only.
     */
    fun inputWeightWUForScript(
        scriptPubKey: ByteArray,
        witnessScript: ByteArray? = null,
        redeemScript: ByteArray? = null,
    ): Long {
        fun byteAt(index: Int): Int = scriptPubKey[index].toInt() and 0xFF
        return when {
            scriptPubKey.size == 25 &&
                byteAt(0) == 0x76 && byteAt(1) == 0xA9 && byteAt(2) == 0x14 &&
                byteAt(23) == 0x88 && byteAt(24) == 0xAC ->
                inputWeightWU(AddressType.LEGACY)

            scriptPubKey.size == 22 && byteAt(0) == 0x00 && byteAt(1) == 0x14 ->
                inputWeightWU(AddressType.SEGWIT)

            scriptPubKey.size == 34 && byteAt(0) == 0x51 && byteAt(1) == 0x20 ->
                inputWeightWU(AddressType.TAPROOT)

            scriptPubKey.size == 23 && byteAt(0) == 0xA9 && byteAt(1) == 0x14 && byteAt(22) == 0x87 -> {
                val parsed = redeemScript?.let(::parseMultisigScript)
                if (parsed != null) {
                    multisigInputWeightWU(
                        github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2SH,
                        parsed.first,
                        parsed.second,
                    )
                } else {
                    // Nested SegWit single-sig (or unknown P2SH shape) - price as P2SH-P2WPKH.
                    inputWeightWU(AddressType.NESTED_SEGWIT)
                }
            }

            scriptPubKey.size == 34 && byteAt(0) == 0x00 && byteAt(1) == 0x20 -> {
                val parsed = witnessScript?.let(::parseMultisigScript)
                when {
                    parsed != null ->
                        multisigInputWeightWU(
                            github.aeonbtc.ibiswallet.data.model.MultisigScriptType.P2WSH,
                            parsed.first,
                            parsed.second,
                        )

                    witnessScript != null ->
                        // Single-sig(ish) P2WSH: 41 non-wit bytes, count + one sig item + script item.
                        41L * 4L + 1 + 73 + compactSizeLength(witnessScript.size) + witnessScript.size

                    else -> inputWeightWU(AddressType.SEGWIT)
                }
            }

            else -> inputWeightWU(AddressType.SEGWIT)
        }
    }

    private fun compactSizeLength(value: Int): Int {
        require(value >= 0) { "CompactSize value must be non-negative" }
        return when {
            value <= 252 -> 1
            value <= 0xFFFF -> 3
            else -> 5
        }
    }

    /**
     * Estimate signed transaction vsize from known components when
     * actual signing is not possible (watch-only wallets).
     *
     * @param numInputs number of transaction inputs
     * @param inputWeightWU weight units per input (from inputWeightWU() or BDK maxWeightToSatisfy)
     * @param outputScriptLengths list of scriptPubKey byte lengths for each output
     * @param hasWitness true when the transaction contains at least one segwit/taproot input
     * @return estimated vsize (ceil of weight/4)
     */
    fun estimateWeightFromComponents(
        numInputs: Int,
        inputWeightWU: Long,
        outputScriptLengths: List<Int>,
        hasWitness: Boolean,
    ): Long =
        estimateWeightFromComponentsMixed(
            inputWeightsWU = List(numInputs.coerceAtLeast(0)) { inputWeightWU },
            outputScriptLengths = outputScriptLengths,
            hasWitness = hasWitness,
        )

    /** [estimateWeightFromComponents] variant with a per-input weight (mixed input types). */
    fun estimateWeightFromComponentsMixed(
        inputWeightsWU: List<Long>,
        outputScriptLengths: List<Int>,
        hasWitness: Boolean,
    ): Long {
        val overheadBytes =
            4 + compactSizeLength(inputWeightsWU.size) + compactSizeLength(outputScriptLengths.size) + 4
        val overheadWU = (overheadBytes * 4L) + if (hasWitness) 2L else 0L

        var totalOutputWU = 0L
        for (scriptLen in outputScriptLengths) {
            totalOutputWU += (8L + compactSizeLength(scriptLen) + scriptLen) * 4L
        }

        return overheadWU + inputWeightsWU.sum() + totalOutputWU
    }

    fun estimateVsizeFromComponents(
        numInputs: Int,
        inputWeightWU: Long,
        outputScriptLengths: List<Int>,
        hasWitness: Boolean,
    ): Double {
        val totalWU =
            estimateWeightFromComponents(
                numInputs = numInputs,
                inputWeightWU = inputWeightWU,
                outputScriptLengths = outputScriptLengths,
                hasWitness = hasWitness,
            )
        return kotlin.math.ceil(totalWU.toDouble() / 4.0)
    }

    /**
     * Bech32 / base58 scriptPubKey payload length used for weight estimates.
     * P2WPKH=22, P2TR=34, P2PKH=25. Unknown → P2WPKH default.
     */
    fun outputScriptLength(address: String?): Int {
        val type = address?.let { detectAddressType(it) } ?: return 22
        return when (type) {
            AddressType.LEGACY -> 25
            AddressType.SEGWIT -> 22
            AddressType.NESTED_SEGWIT -> 23
            AddressType.TAPROOT -> 34
        }
    }

    /**
     * Estimate signed vsize for an on-chain spend (LN L1 / collab paths without BDK dry-run).
     * Uses largest input weight when UTXO types mix; defaults to P2WPKH for unknown addresses.
     *
     * @param inputAddresses one entry per selected (or all spendable) UTXO address
     * @param outputAddresses recipient scripts; empty treated as one P2WPKH
     * @param includeChange add one change output sized like typical wallet change of [changeAddress]
     */
    fun estimateOnchainSendWeightWU(
        inputAddresses: List<String>,
        outputAddresses: List<String>,
        includeChange: Boolean = false,
        changeAddress: String? = null,
    ): Long {
        val inputs = inputAddresses.ifEmpty { listOf("") }
        // Sum per-input weights (not heaviest × N) so multi-input sweeps are accurate.
        val inputTypes = inputs.map { detectAddressType(it) ?: AddressType.SEGWIT }
        val inputWU = inputTypes.sumOf { inputWeightWU(it) }
        val hasWitness = inputTypes.any { it != AddressType.LEGACY }
        val outputs =
            buildList {
                if (outputAddresses.isEmpty()) {
                    add(22)
                } else {
                    outputAddresses.forEach { add(outputScriptLength(it)) }
                }
                if (includeChange) {
                    add(outputScriptLength(changeAddress))
                }
            }
        val overheadBytes =
            4 + compactSizeLength(inputs.size) + compactSizeLength(outputs.size) + 4
        val overheadWU = (overheadBytes * 4L) + if (hasWitness) 2L else 0L
        var totalOutputWU = 0L
        for (scriptLen in outputs) {
            totalOutputWU += (8L + compactSizeLength(scriptLen) + scriptLen) * 4L
        }
        return overheadWU + inputWU + totalOutputWU
    }

    fun estimateOnchainSendVsize(
        inputAddresses: List<String>,
        outputAddresses: List<String>,
        includeChange: Boolean = false,
        changeAddress: String? = null,
    ): Double {
        val weight =
            estimateOnchainSendWeightWU(
                inputAddresses = inputAddresses,
                outputAddresses = outputAddresses,
                includeChange = includeChange,
                changeAddress = changeAddress,
            )
        return kotlin.math.ceil(weight.toDouble() / 4.0)
    }

    /**
     * LND WalletKit / btcwallet fee - floor(weightWU * satPerKw / 1000).
     * Matches chainfee.SatPerKWeight.FeeForWeight style used by SendOutputs.
     */
    fun lndFeeForWeight(
        weightWU: Long,
        satPerKw: Long,
    ): Long {
        if (weightWU <= 0L || satPerKw <= 0L) return 0L
        return (weightWU * satPerKw) / 1000L
    }

    /**
     * Fee for a sweep/send sized the way LND SendOutputs does - via sat/kWU on weight,
     * not ceil(sat/vB * vsize). Adds +1 sat cushion for DER / estimate drift.
     */
    fun estimateOnchainSendFeeSats(
        satPerVb: Double,
        inputAddresses: List<String>,
        outputAddresses: List<String>,
        includeChange: Boolean = false,
        changeAddress: String? = null,
    ): Long {
        if (satPerVb <= 0.0) return 0L
        val weight =
            estimateOnchainSendWeightWU(
                inputAddresses = inputAddresses,
                outputAddresses = outputAddresses,
                includeChange = includeChange,
                changeAddress = changeAddress,
            )
        val satPerKw = feeRateToSatPerKwu(satPerVb).toLong().coerceAtLeast(1L)
        // Ceil division + cushion so amount+fee covers WalletKit construction.
        val exact = (weight * satPerKw + 999L) / 1000L
        return (exact + 1L).coerceAtLeast(1L)
    }

    // ── Backup JSON Parsing ──────────────────────────────────────────

    /**
     * Parsed wallet backup data - pure data extracted from JSON,
     * before any BDK/Android operations.
     */
    data class BackupWalletData(
        val name: String,
        val addressType: AddressType,
        val network: String, // "BITCOIN"
        val seedFormat: String, // "BIP39" etc.
        val keyMaterial: String,
        val isWatchOnly: Boolean,
        val customDerivationPath: String?,
        val passphrase: String? = null,
    )

    /**
     * Parse a backup JSON object into a BackupWalletData.
     * Extracts and validates fields with sensible defaults.
     * Throws if required fields (wallet, keyMaterial with mnemonic or xpub) are missing.
     *
     * @param walletJson the "wallet" sub-object
     * @param keyMaterialJson the "keyMaterial" sub-object
     */
    fun parseBackupJson(
        walletJson: org.json.JSONObject,
        keyMaterialJson: org.json.JSONObject,
    ): BackupWalletData {
        val addressType =
            parseSupportedAddressType(
                rawAddressType = walletJson.optString("addressType", AddressType.SEGWIT.name),
                default = AddressType.SEGWIT,
            )

        val network =
            parseSupportedWalletNetwork(
                rawNetwork = walletJson.optString("network", WalletNetwork.BITCOIN.name),
                default = WalletNetwork.BITCOIN,
            ).name

        val seedFormat = try {
            walletJson.optString("seedFormat", "BIP39").ifBlank { "BIP39" }
        } catch (_: Exception) {
            "BIP39"
        }

        val mnemonic = keyMaterialJson.optNonBlankString("mnemonic")
        val privateKey = keyMaterialJson.optNonBlankString("privateKey")
        val extendedPrivateKey = keyMaterialJson.optNonBlankString("extendedPrivateKey")
        val watchAddress = keyMaterialJson.optNonBlankString("watchAddress")
        val xpub = keyMaterialJson.optNonBlankString("extendedPublicKey")
        val passphrase = keyMaterialJson.optNonBlankString("passphrase")
        // Legacy full backups stored xprv/zprv under extendedPublicKey.
        val legacyExtendedPrivate = xpub?.takeIf { isExtendedPrivateKeyMaterial(it) }

        val keyMaterial =
            mnemonic
                ?: privateKey
                ?: extendedPrivateKey
                ?: legacyExtendedPrivate
                ?: watchAddress
                ?: xpub
                ?: throw IllegalStateException("No key material found in backup")

        val isWatchOnly =
            mnemonic == null &&
                privateKey == null &&
                extendedPrivateKey == null &&
                legacyExtendedPrivate == null

        val customDerivationPath = walletJson.optNonBlankString("derivationPath")

        return BackupWalletData(
            name = walletJson.optString("name", "Restored Wallet"),
            addressType = addressType,
            network = network,
            seedFormat = seedFormat,
            keyMaterial = keyMaterial,
            isWatchOnly = isWatchOnly,
            customDerivationPath = customDerivationPath,
            passphrase = passphrase,
        )
    }

    private fun org.json.JSONObject.optNonBlankString(name: String): String? =
        optString(name, null.toString()).let { value ->
            if (value == "null" || value.isBlank()) null else value
        }

    // ── Fee Estimation JSON Parsing ──────────────────────────────────

    /**
     * Parsed fee estimates - pure data from mempool.space JSON.
     */
    data class ParsedFeeEstimates(
        val fastestFee: Double,
        val halfHourFee: Double,
        val hourFee: Double,
        val minimumFee: Double,
    )

    /**
     * Parse a mempool.space-compatible fee estimation JSON string.
     *
     * Both `/api/v1/fees/precise` and `/api/v1/fees/recommended` use the
     * same field names. Missing buckets, malformed JSON, non-numeric values,
     * non-finite numbers, non-positive values, or absurdly large rates throw
     * [IllegalArgumentException].
     *
     * Buckets are coerced to a monotonically non-increasing series
     * (fastestFee >= halfHourFee >= hourFee >= minimumFee) and clamped to a
     * sanity ceiling.
     */
    fun parseFeeEstimatesJson(jsonString: String): ParsedFeeEstimates {
        val json =
            try {
                org.json.JSONObject(jsonString)
            } catch (e: Exception) {
                throw IllegalArgumentException("Fee response is not valid JSON", e)
            }

        fun bucket(name: String): Double {
            if (!json.has(name)) {
                throw IllegalArgumentException("Fee response is missing $name")
            }
            val value = json.optDouble(name, Double.NaN)
            if (value.isNaN() || value.isInfinite()) {
                throw IllegalArgumentException("Fee response has non-numeric $name")
            }
            if (value <= 0.0 || value > MAX_FEE_RATE_SAT_VB) {
                throw IllegalArgumentException("Fee response has out-of-range $name - $value")
            }
            return value
        }

        val fastest = bucket("fastestFee")
        val halfHour = bucket("halfHourFee")
        val hour = bucket("hourFee")
        val minimum = bucket("minimumFee")

        // Coerce to a non-increasing series. Some misbehaving providers return
        // hourFee > fastestFee; the wallet UI cannot make sense of that and the
        // safe interpretation is "use the higher rate" rather than letting the
        // user pick a 'cheap' bucket that is actually higher than fastest.
        val normalizedHalfHour = halfHour.coerceAtMost(fastest)
        val normalizedHour = hour.coerceAtMost(normalizedHalfHour)
        val normalizedMinimum = minimum.coerceAtMost(normalizedHour)

        return ParsedFeeEstimates(
            fastestFee = fastest,
            halfHourFee = normalizedHalfHour,
            hourFee = normalizedHour,
            minimumFee = normalizedMinimum,
        )
    }

    fun normalizeBip39DerivationPath(rawPath: String): String {
        var normalized =
            rawPath.trim()
                .replace(" ", "")
                .replace('h', '\'')
                .replace('H', '\'')
                .removeSuffix("/")
        if (normalized.startsWith("M/")) {
            normalized = "m/" + normalized.removePrefix("M/")
        }
        if (normalized.equals("m", ignoreCase = true)) return "m"
        if (!normalized.startsWith("m/")) {
            normalized = "m/$normalized"
        }
        return normalized
    }

    fun bip39AccountDerivationPath(rawPath: String): String {
        val normalized = normalizeBip39DerivationPath(rawPath)
        if (normalized == "m") return "m"
        val segments = normalized.removePrefix("m/").split("/")
        require(segments.isNotEmpty() && segments.all { it.matches(Regex("^\\d+'?$")) }) {
            "Invalid derivation path - $rawPath"
        }
        require(segments.size <= 16) {
            "Invalid derivation path - $rawPath"
        }
        val accountSegments =
            if (segments.last() == "0" || segments.last() == "1") {
                segments.dropLast(1)
            } else {
                segments
            }
        return if (accountSegments.isEmpty()) "m" else "m/" + accountSegments.joinToString("/")
    }

    fun isValidBip39DerivationPath(rawPath: String): Boolean =
        try {
            bip39AccountDerivationPath(rawPath)
            true
        } catch (_: Exception) {
            false
        }

    fun persistableDerivationPath(
        rawPath: String,
        defaultPath: String,
        currentPath: String? = null,
    ): String {
        if (rawPath.isBlank()) return defaultPath
        val normalized = normalizeBip39DerivationPath(rawPath)
        val account = bip39AccountDerivationPath(normalized)
        val defaultAccount = bip39AccountDerivationPath(defaultPath)
        if (account == defaultAccount) return defaultPath
        if (currentPath != null) {
            val currentAccount = bip39AccountDerivationPath(currentPath)
            if (account == currentAccount) return currentPath
        }
        return normalized
    }

    fun persistableBip39DerivationPath(
        rawPath: String,
        addressType: AddressType,
        currentPath: String? = null,
    ): String =
        persistableDerivationPath(
            rawPath = rawPath,
            defaultPath = addressType.defaultPath,
            currentPath = currentPath,
        )

    fun originPathFromDerivationPath(rawPath: String): String {
        val account = bip39AccountDerivationPath(rawPath)
        return if (account == "m") "" else account.removePrefix("m/")
    }

    fun matchingAddressTypeForPath(rawPath: String): AddressType? {
        if (rawPath.isBlank()) return null
        val account =
            try {
                bip39AccountDerivationPath(rawPath)
            } catch (_: Exception) {
                return null
            }
        return AddressType.entries.firstOrNull {
            bip39AccountDerivationPath(it.defaultPath) == account
        }
    }

    /**
     * Allocation-light hex decoder. Avoids the per-byte String/boxing churn of
     * `chunked(2).map { it.toInt(16) }` on multi-hundred-KB transaction hex.
     */
    fun hexToByteArray(hex: String): ByteArray {
        val length = hex.length
        require(length % 2 == 0) { "Hex string must have even length" }
        val out = ByteArray(length / 2)
        var source = 0
        var target = 0
        while (source < length) {
            val high = Character.digit(hex[source], 16)
            val low = Character.digit(hex[source + 1], 16)
            require(high >= 0 && low >= 0) { "Invalid hex character" }
            out[target++] = ((high shl 4) or low).toByte()
            source += 2
        }
        return out
    }

    fun bytesToHex(bytes: ByteArray): String {
        val digits = "0123456789abcdef"
        val chars = CharArray(bytes.size * 2)
        var index = 0
        for (byte in bytes) {
            val value = byte.toInt() and 0xFF
            chars[index++] = digits[value ushr 4]
            chars[index++] = digits[value and 0x0F]
        }
        return String(chars)
    }

    const val MAX_FEE_RATE_SAT_VB = 2_000.0
}
