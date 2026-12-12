package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.MultisigCosigner
import github.aeonbtc.ibiswallet.data.model.MultisigScriptType
import github.aeonbtc.ibiswallet.data.model.MultisigWalletConfig
import org.bitcoindevkit.Descriptor
import org.bitcoindevkit.Mnemonic
import org.bitcoindevkit.Network
import org.bitcoindevkit.NetworkKind

/**
 * Pure helpers backing the multisig creation wizard. Everything here is
 * deterministic and safe to unit test without Android/BDK persistence.
 */
object MultisigWizardSupport {
    const val MIN_COSIGNERS = 2
    const val MAX_COSIGNERS = 15
    const val MAX_COSIGNER_ACCOUNT = 100

    private val VALID_SEED_WORD_COUNTS = setOf(12, 15, 18, 21, 24)
    private val FINGERPRINT_REGEX = Regex("^[0-9a-f]{8}$")

    /**
     * Account key for [scriptType]: BIP48 (`.../2'`, `.../1'`, `.../0'`) for the
     * SegWit and legacy vaults, BIP87 (`87'/coin'/account'`) for Taproot, which
     * has no script-type level.
     */
    fun defaultDerivationPath(
        scriptType: MultisigScriptType,
        account: Int = 0,
    ): String {
        require(account in 0..MAX_COSIGNER_ACCOUNT) { "Account out of range" }
        if (scriptType == MultisigScriptType.P2TR) return "87'/0'/$account'"
        val scriptIndex = expectedScriptIndex(scriptType) ?: 2
        return "48'/0'/$account'/$scriptIndex'"
    }

    /** BIP48 script-type index, or null for the script-agnostic BIP87 Taproot path. */
    fun expectedScriptIndex(scriptType: MultisigScriptType): Int? =
        when (scriptType) {
            MultisigScriptType.P2WSH -> 2
            MultisigScriptType.P2SH_P2WSH -> 1
            MultisigScriptType.P2SH -> 0
            MultisigScriptType.P2TR -> null
        }

    /** True when [path] follows this app's convention for [scriptType]. */
    fun pathMatchesScriptType(
        path: String,
        scriptType: MultisigScriptType,
    ): Boolean {
        val normalized = normalizePath(path)
        val scriptIndex = expectedScriptIndex(scriptType)
        if (scriptIndex == null) {
            val segments = normalized.split('/')
            // BIP87, or the BIP48 Taproot script index other wallets use.
            return (segments.size == 3 && normalized.startsWith("87'/0'/")) ||
                (segments.size == 4 && normalized.startsWith("48'/0'/") && normalized.endsWith("/3'"))
        }
        return normalized.endsWith("/$scriptIndex'")
    }

    data class CosignerKey(
        val fingerprint: String,
        val derivationPath: String,
        val xpub: String,
        val xprv: String,
    ) {
        fun toCosigner(label: String? = null): MultisigCosigner =
            MultisigCosigner(
                fingerprint = fingerprint,
                derivationPath = derivationPath,
                xpub = xpub,
                label = label,
            )

        /** Never expose the account xprv through logs or string templates. */
        override fun toString(): String = "CosignerKey(fingerprint=$fingerprint, path=$derivationPath, xprv=[REDACTED])"
    }

    /**
     * BIP39-only derivation of a BIP48 account key. Electrum-native seeds are
     * deliberately excluded - their derivation differs and the wizard's default
     * path would not match what the device actually signs with.
     */
    fun keyFromMnemonic(
        mnemonic: String,
        passphrase: String?,
        scriptType: MultisigScriptType,
        account: Int = 0,
        customPath: String? = null,
    ): CosignerKey? =
        runCatching {
            val custom =
                customPath?.let(::normalizePath)?.takeIf { it.isNotBlank() }
            if (custom != null) {
                if (!isValidOriginPath(custom)) return null
            } else if (account !in 0..MAX_COSIGNER_ACCOUNT) {
                return null
            }
            val words = normalizeMnemonicInput(mnemonic)
            val wordCount = words.split(' ').count { it.isNotBlank() }
            if (wordCount !in VALID_SEED_WORD_COUNTS) return null
            // Validate the checksum and derive from BDK's canonical phrase so the
            // fingerprint always matches what the single-sig import path derives.
            val canonical = Mnemonic.fromString(words).use { it.toString() }
            val seed =
                ElectrumSeedUtil.bip39MnemonicToSeed(
                    canonical,
                    passphrase?.takeIf { it.isNotBlank() },
                )
            val path =
                if (custom != null) {
                    "m/$custom"
                } else {
                    "m/${defaultDerivationPath(scriptType, account)}"
                }
            val fingerprint = ElectrumSeedUtil.computeMasterFingerprint(seed)
            val xprv = ElectrumSeedUtil.deriveXprv(seed, path)
            CosignerKey(
                fingerprint = fingerprint,
                derivationPath = normalizePath(path),
                xpub = ElectrumSeedUtil.xpubFromXprv(xprv),
                xprv = xprv,
            )
        }.getOrNull()

    /**
     * True when [key] is the account key [cosigner] lists - same xpub (SLIP-132
     * versions normalized) and same master fingerprint. Binding by xpub, never
     * fingerprint alone: a fingerprint can be shared by several slots and says
     * nothing about whether the key belongs to this quorum. Never throws.
     */
    fun matchesCosigner(
        key: CosignerKey,
        cosigner: MultisigCosigner,
    ): Boolean =
        runCatching {
            val keyXpub = BitcoinUtils.convertToXpub(key.xpub)
            val cosignerXpub = BitcoinUtils.convertToXpub(cosigner.xpub)
            keyXpub.equals(cosignerXpub, ignoreCase = true) &&
                cosigner.fingerprint.equals(key.fingerprint, ignoreCase = true)
        }.getOrDefault(false)

    /** Index of the quorum cosigner [key] belongs to, or null when it does not. */
    fun cosignerIndexFor(
        config: MultisigWalletConfig,
        key: CosignerKey,
    ): Int? =
        config.cosigners.indexOfFirst { matchesCosigner(key, it) }.takeIf { it >= 0 }

    private val originXprvRegex = Regex("""^\[([0-9a-fA-F]{8})/([^]]+)](xprv[1-9A-HJ-NP-Za-km-z]+)$""")

    /**
     * Resolve the signing key a user supplied for an existing [config] - either an
     * `[fingerprint/path]xprv`, or a BIP39 phrase (+ passphrase). Ownership is
     * proven by deriving at the cosigner's own path and comparing the xpub, never
     * by fingerprint alone - a fingerprint can be shared by several slots and
     * says nothing about whether the key belongs to this quorum. Never throws.
     */
    fun resolveLocalKey(
        input: String,
        passphrase: String?,
        config: MultisigWalletConfig,
    ): CosignerKey? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null
        originXprvRegex.find(trimmed)?.let { match ->
            val path = normalizePath(match.groupValues[2])
            if (!isValidOriginPath(path)) return null
            val xprv = match.groupValues[3]
            val xpub = runCatching { ElectrumSeedUtil.xpubFromXprv(xprv) }.getOrNull() ?: return null
            return CosignerKey(match.groupValues[1].lowercase(), path, xpub, xprv)
        }
        return runCatching {
            val words = normalizeMnemonicInput(trimmed)
            if (words.split(' ').count { it.isNotBlank() } !in VALID_SEED_WORD_COUNTS) return null
            val canonical = Mnemonic.fromString(words).use { it.toString() }
            val seed =
                ElectrumSeedUtil.bip39MnemonicToSeed(canonical, passphrase?.takeIf { it.isNotBlank() })
            val fingerprint = ElectrumSeedUtil.computeMasterFingerprint(seed)
            config.cosigners.firstNotNullOfOrNull { cosigner ->
                if (!cosigner.fingerprint.equals(fingerprint, ignoreCase = true)) return@firstNotNullOfOrNull null
                val path = normalizePath(cosigner.derivationPath)
                if (!isValidOriginPath(path)) return@firstNotNullOfOrNull null
                val xprv = ElectrumSeedUtil.deriveXprv(seed, "m/$path")
                val xpub = ElectrumSeedUtil.xpubFromXprv(xprv)
                if (xpub == BitcoinUtils.convertToXpub(cosigner.xpub)) {
                    CosignerKey(fingerprint, path, xpub, xprv)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    /**
     * Resolve every signing key a user supplied for an existing [config]. Each
     * non-blank line of [input] is one entry - a BIP39 phrase or an
     * `[fingerprint/path]xprv` - sharing one optional [passphrase]. All-or-nothing:
     * a single line that resolves to nothing rejects the whole input, so a
     * partially-attached quorum is never built silently. Never throws.
     */
    fun resolveLocalKeys(
        input: String,
        passphrase: String?,
        config: MultisigWalletConfig,
    ): List<CosignerKey> {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return emptyList()
        val resolved =
            trimmed.lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { line -> resolveLocalKey(line, passphrase, config) }
                .toList()
        if (resolved.any { it == null }) return emptyList()
        return resolved.filterNotNull().distinctBy { it.xpub }
    }

    /** Trim, lowercase and collapse whitespace so typed/pasted phrases compare equal. */
    fun normalizeMnemonicInput(mnemonic: String): String =
        mnemonic.trim().lowercase(java.util.Locale.ROOT).split(Regex("\\s+")).filter { it.isNotBlank() }
            .joinToString(" ")

    /**
     * True when [input] contains a `sortedmulti_a` expression. The pinned
     * Miniscript parser (bdk 3.1.1) cannot parse it, so imports fail closed
     * instead of being rebuilt into a different wallet.
     */
    fun looksLikeSortedMultiA(input: String): Boolean =
        input.contains("sortedmulti_a(", ignoreCase = true)

    /**
     * Parse cosigner material from any format the import flow already accepts.
     *
     * Full multisig descriptors/BSMS/Caravan/keystore JSON keep their per-key
     * paths. Bare `fingerprint - xpub` lines have no path, so they fall back to
     * [defaultDerivationPath]. Never throws.
     */
    fun parseExternalCosigners(
        text: String,
        defaultDerivationPath: String,
    ): List<MultisigCosigner> {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return emptyList()

        MultisigWalletParser.parse(trimmed)?.let { config ->
            val valid =
                config.cosigners.filter {
                    isValidPublicExtendedKey(it.xpub) && isValidOriginPath(it.derivationPath)
                }
            // All-or-nothing - a config with one bad key must not silently drop it.
            if (valid.size == config.cosigners.size && valid.isNotEmpty()) return valid
            return emptyList()
        }

        val fallbackPath = normalizePath(defaultDerivationPath)
        val parsed =
            trimmed.lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .mapNotNull { line -> parseSingleLine(line, fallbackPath) }
                .filter { isValidOriginPath(it.derivationPath) }
                .toList()
        return parsed.distinctBy { it.xpub }
    }

    private val originCosignerRegex =
        Regex("""\[\s*([0-9a-fA-F]{8})\s*/\s*([^]]+?)\s*]\s*((?:[xyzXYZ]pub)[1-9A-HJ-NP-Za-km-z]+)""")
    private val colonCosignerRegex =
        Regex("""^\s*([0-9a-fA-F]{8})\s*[:=]\s*((?:[xyzXYZ]pub)[1-9A-HJ-NP-Za-km-z]+)\s*$""")

    private fun parseSingleLine(
        line: String,
        fallbackPath: String,
    ): MultisigCosigner? {
        originCosignerRegex.find(line)?.let { match ->
            return buildCosigner(
                fingerprint = match.groupValues[1],
                path = match.groupValues[2],
                xpub = match.groupValues[3],
            )
        }
        colonCosignerRegex.find(line)?.let { match ->
            return buildCosigner(
                fingerprint = match.groupValues[1],
                path = fallbackPath,
                xpub = match.groupValues[2],
            )
        }
        return null
    }

    private fun buildCosigner(
        fingerprint: String,
        path: String,
        xpub: String,
    ): MultisigCosigner? =
        runCatching {
            val normalizedXpub = BitcoinUtils.convertToXpub(xpub)
            if (!isValidPublicExtendedKey(normalizedXpub)) return null
            MultisigCosigner(
                fingerprint = fingerprint.lowercase(),
                derivationPath = normalizePath(path),
                xpub = normalizedXpub,
            )
        }.getOrNull()

    /**
     * Structural check of a BIP32 public extended key - Base58Check decodes to 78
     * bytes with a public version, and the key is a valid compressed point
     * prefix. Typo'd or truncated keys fail here instead of at wallet creation.
     */
    fun isValidPublicExtendedKey(xpub: String): Boolean =
        runCatching {
            val payload = BitcoinUtils.Base58.decodeChecked(xpub)
            payload.size == 78 &&
                payload[0] == 0x04.toByte() && payload[1] == 0x88.toByte() &&
                payload[2] == 0xB2.toByte() && payload[3] == 0x1E.toByte() &&
                (payload[45] == 0x02.toByte() || payload[45] == 0x03.toByte())
        }.getOrDefault(false)

    private val validPathRegex = Regex("""^\d+['h]?(/\d+['h]?)*$""")

    /** True for a plain BIP32 origin path, e.g. `48'/0'/0'/2'` (no `m/`, no wildcards). */
    fun isValidOriginPath(path: String): Boolean {
        val normalized = normalizePath(path)
        return normalized.isNotEmpty() && validPathRegex.matches(normalized) &&
            normalized.split('/').all { it.trimEnd('\'', 'h').toLongOrNull()?.let { n -> n < 0x80000000L } == true }
    }

    fun buildConfig(
        name: String?,
        threshold: Int,
        scriptType: MultisigScriptType,
        cosigners: List<MultisigCosigner>,
        sorted: Boolean = true,
    ): MultisigWalletConfig? {
        if (cosigners.size !in MIN_COSIGNERS..MAX_COSIGNERS) return null
        if (threshold !in 1..cosigners.size) return null
        if (cosigners.any { !FINGERPRINT_REGEX.matches(it.fingerprint) }) return null
        if (cosigners.any { !isValidOriginPath(it.derivationPath) }) return null
        if (cosigners.any { !isValidPublicExtendedKey(it.xpub) }) return null
        return MultisigWalletParser.buildConfig(
            name = name,
            threshold = threshold,
            scriptType = scriptType,
            cosigners = cosigners,
            sorted = sorted,
        )
    }

    /**
     * Rebuild the quorum descriptor with every supplied local cosigner xprv in
     * place of its xpub, so a wallet holding enough keys signs on its own.
     * Binding is by xpub (never fingerprint alone); a key that matches no
     * cosigner fails the whole build instead of being dropped silently.
     * Returned pair is checksum-free (the repository normalizes on load); it is
     * only ever persisted as spend-secret material.
     */
    fun buildLocalCosignerMaterial(
        config: MultisigWalletConfig,
        localKeys: List<CosignerKey>,
    ): String? {
        if (localKeys.isEmpty()) return null
        val localByIndex = mutableMapOf<Int, CosignerKey>()
        for (key in localKeys) {
            val matchedIndex = cosignerIndexFor(config, key) ?: return null
            if (!MultisigWalletParser.localXprvMatchesCosigner(key.xprv, config.cosigners[matchedIndex].xpub)) {
                return null
            }
            localByIndex.putIfAbsent(matchedIndex, key)
        }
        if (localByIndex.isEmpty()) return null

        fun keyExpression(
            position: Int,
            cosigner: MultisigCosigner,
            branch: Int,
        ): String {
            val normalizedPath = normalizePath(cosigner.derivationPath)
            localByIndex[position]?.let { local ->
                return "[${local.fingerprint}/$normalizedPath]${local.xprv}/$branch/*"
            }
            return "[${cosigner.fingerprint.lowercase()}/$normalizedPath]" +
                "${BitcoinUtils.convertToXpub(cosigner.xpub)}/$branch/*"
        }

        fun descriptor(branch: Int): String {
            val keys =
                config.cosigners.withIndex().joinToString(",") { (position, cosigner) ->
                    keyExpression(position, cosigner, branch)
                }
            val functionName = TaprootMultisigPolicy.multisigFunction(config.isSorted, config.scriptType)
            val inner = "$functionName(${config.threshold},$keys)"
            return TaprootMultisigPolicy.wrap(inner, config.scriptType)
        }

        return "${descriptor(0)}\n${descriptor(1)}"
    }

    /** Single-signer convenience overload of [buildLocalCosignerMaterial]. */
    fun buildLocalCosignerMaterial(
        config: MultisigWalletConfig,
        localKey: CosignerKey,
    ): String? = buildLocalCosignerMaterial(config, listOf(localKey))

    /**
     * BIP-129 BSMS descriptor record (unencrypted) - version, descriptor template
     * with per-key branch wildcards, path restrictions, and the first address.
     */
    fun exportBsms(
        config: MultisigWalletConfig,
        firstAddress: String?,
    ): String? {
        val address = firstAddress?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val functionName = TaprootMultisigPolicy.multisigFunction(config.isSorted, config.scriptType)
        val keys =
            config.cosigners.joinToString(",") { cosigner ->
                val path = normalizePath(cosigner.derivationPath)
                "[${cosigner.fingerprint.lowercase()}/$path]" +
                    "${BitcoinUtils.convertToXpub(cosigner.xpub)}/**"
            }
        val inner = "$functionName(${config.threshold},$keys)"
        val descriptor = TaprootMultisigPolicy.wrap(inner, config.scriptType)
        return buildString {
            appendLine("BSMS 1.0")
            appendLine(withChecksum(descriptor))
            appendLine("/0/*,/1/*")
            appendLine(address)
        }.trimEnd()
    }

    /** Caravan-style JSON; keeps each cosigner's own path, so it is lossless for mixed paths. */
    fun exportCaravanJson(config: MultisigWalletConfig): String? {
        // Caravan builds sortedmulti, and has no taproot/NUMS support. An unsorted
        // multi() or a Taproot quorum would import as a different wallet, so refuse
        // instead of writing a misleading config.
        if (!config.isSorted || config.scriptType == MultisigScriptType.P2TR) return null
        val keys =
            org.json.JSONArray().apply {
                config.cosigners.forEachIndexed { index, cosigner ->
                    put(
                        org.json.JSONObject().apply {
                            put("name", cosigner.label ?: "Cosigner ${index + 1}")
                            put("bip32Path", "m/${normalizePath(cosigner.derivationPath)}")
                            put("xpub", cosigner.xpub)
                            put("xfp", cosigner.fingerprint)
                        },
                    )
                }
            }
        return org.json.JSONObject()
            .apply {
                put("name", config.name ?: "Multisig")
                // Caravan switches on P2SH_P2WSH (underscore), not P2SH-P2WSH.
                put("addressType", config.scriptType.name)
                put("network", "mainnet")
                put(
                    "quorum",
                    org.json.JSONObject().apply {
                        put("requiredSigners", config.threshold)
                        put("totalSigners", config.totalCosigners)
                    },
                )
                put("extendedPublicKeys", keys)
            }.toString(2)
    }

    /** Checksummed descriptor pair for display/copy (import accepts this as-is). */
    fun exportDescriptorPair(config: MultisigWalletConfig): String =
        "${withChecksum(config.externalDescriptor)}\n${withChecksum(config.internalDescriptor)}"

    /**
     * Single BIP389 multipath descriptor with receive/change branch wildcards for
     * coordinators such as Sparrow that accept one descriptor for both branches.
     * The two-line pair is still used internally and for BSMS/Caravan exports.
     */
    fun exportMultipathDescriptor(config: MultisigWalletConfig): String {
        val functionName = TaprootMultisigPolicy.multisigFunction(config.isSorted, config.scriptType)
        val keys =
            config.cosigners.joinToString(",") { cosigner ->
                val path = normalizePath(cosigner.derivationPath)
                "[${cosigner.fingerprint.lowercase()}/$path]" +
                    "${BitcoinUtils.convertToXpub(cosigner.xpub)}/<0;1>/*"
            }
        val inner = "$functionName(${config.threshold},$keys)"
        val descriptor = TaprootMultisigPolicy.wrap(inner, config.scriptType)
        return withChecksum(descriptor)
    }

    /** First [count] receive addresses plus the first change address. */
    fun deriveAddressPreview(
        config: MultisigWalletConfig,
        count: Int = 3,
    ): List<String> =
        runCatching {
            val networkKind = NetworkKind.MAIN
            val network = Network.BITCOIN
            val external = Descriptor(config.externalDescriptor, networkKind)
            val internal = Descriptor(config.internalDescriptor, networkKind)
            try {
                val addresses = ArrayList<String>(count + 1)
                for (index in 0 until count) {
                    addresses.add(external.deriveAddress(index.toUInt(), network).toString())
                }
                addresses.add(internal.deriveAddress(0u, network).toString())
                addresses
            } finally {
                external.close()
                internal.close()
            }
        }.getOrDefault(emptyList())

    enum class QuorumWarning {
        DUPLICATE_FINGERPRINT,
        PATH_MISMATCH,
    }

    /** Non-blocking warnings - correctness is still enforced by [buildConfig]. */
    fun quorumWarnings(
        cosigners: List<MultisigCosigner>,
        scriptType: MultisigScriptType,
    ): List<QuorumWarning> {
        val warnings = mutableListOf<QuorumWarning>()
        val fingerprints = cosigners.map { it.fingerprint.lowercase() }
        if (fingerprints.size != fingerprints.toSet().size) {
            warnings.add(QuorumWarning.DUPLICATE_FINGERPRINT)
        }
        if (cosigners.any { !pathMatchesScriptType(it.derivationPath, scriptType) }) {
            warnings.add(QuorumWarning.PATH_MISMATCH)
        }
        return warnings
    }

    fun normalizePath(path: String): String =
        path.trim().removePrefix("m/").removePrefix("/").trimEnd('/')

    // ── BIP-380 descriptor checksum ──────────────────────────────────

    private const val DESCRIPTOR_INPUT_CHARSET =
        "0123456789()[],'/*abcdefgh@:\$%{}IJKLMNOPQRSTUVWXYZ&+-.;<=>?!^_|~ijklmnopqrstuvwxyzABCDEFGH`#\"\\ "
    private const val DESCRIPTOR_CHECKSUM_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    private val DESCRIPTOR_GENERATOR =
        longArrayOf(0xf5dee51989L, 0xa9fdca3312L, 0x1bab10e32dL, 0x3706b1677aL, 0x644d626ffdL)

    fun withChecksum(descriptor: String): String {
        val base = BitcoinUtils.stripDescriptorChecksum(descriptor)
        val checksum = descriptorChecksum(base) ?: return base
        return "$base#$checksum"
    }

    fun descriptorChecksum(descriptor: String): String? {
        val symbols = ArrayList<Int>(descriptor.length * 2)
        var cls = 0
        var clsCount = 0
        for (char in descriptor) {
            val position = DESCRIPTOR_INPUT_CHARSET.indexOf(char)
            if (position < 0) return null
            symbols.add(position and 31)
            cls = cls * 3 + (position shr 5)
            clsCount += 1
            if (clsCount == 3) {
                symbols.add(cls)
                cls = 0
                clsCount = 0
            }
        }
        if (clsCount > 0) symbols.add(cls)
        repeat(8) { symbols.add(0) }
        val value = descriptorPolymod(symbols) xor 1L
        val checksum = CharArray(8)
        for (index in 0 until 8) {
            checksum[index] =
                DESCRIPTOR_CHECKSUM_CHARSET[((value ushr (5 * (7 - index))) and 31L).toInt()]
        }
        return String(checksum)
    }

    private fun descriptorPolymod(symbols: List<Int>): Long {
        var chk = 1L
        for (symbol in symbols) {
            val top = chk ushr 35
            chk = ((chk and 0x7ffffffffL) shl 5) xor symbol.toLong()
            for (index in 0 until 5) {
                if (((top ushr index) and 1L) == 1L) {
                    chk = chk xor DESCRIPTOR_GENERATOR[index]
                }
            }
        }
        return chk
    }
}
