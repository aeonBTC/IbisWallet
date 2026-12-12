package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.MultisigCosigner
import github.aeonbtc.ibiswallet.data.model.MultisigScriptType
import github.aeonbtc.ibiswallet.data.model.MultisigWalletConfig
import org.json.JSONArray
import org.json.JSONObject

object MultisigWalletParser {
    // Matches wsh(...), sh(wsh(...)), legacy sh(...) and Taproot tr(...) so
    // existing vaults of every multisig script type can be parsed.
    private val descriptorPrefixRegex = Regex("""^(wsh|sh|tr)\s*\(""", RegexOption.IGNORE_CASE)
    // Includes uppercase Ypub/Zpub (SLIP-132 multisig versions used by
    // Electrum/Specter exports) alongside lowercase xpub/ypub/zpub.
    private val xpubRegex = Regex("""[xyzYZ]pub[1-9A-HJ-NP-Za-km-z]+""")
    private val extendedKeyRegex = Regex("""(?:[xyzYZ]pub|[xyz]prv)[1-9A-HJ-NP-Za-km-z]+""")
    private val policyRegex = Regex("""(\d+)\s*(?:of|/)\s*(\d+)""", RegexOption.IGNORE_CASE)
    private val keyLineRegex = Regex("""^\s*([0-9a-fA-F]{8})\s*[:=]\s*([xyzYZ]pub[1-9A-HJ-NP-Za-km-z]+)\s*$""")

    fun looksLikeMultisig(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return false
        val lowered = trimmed.lowercase()
        val hasMultisigFunction =
            lowered.contains("multi(") ||
                lowered.contains("sortedmulti(") ||
                lowered.contains("multi_a(") ||
                lowered.contains("sortedmulti_a(")
        return hasMultisigFunction ||
            lowered.contains("bsms") ||
            lowered.contains("\"quorum\"") ||
            lowered.contains("\"extendedpublickeys\"") ||
            lowered.contains("\"recv_descriptor\"") ||
            lowered.contains("\"receive_descriptor\"") ||
            lowered.contains("\"descriptor\"") && hasMultisigFunction ||
            lowered.contains("policy:") && lowered.contains(" of ")
    }

    /**
     * Parse any supported multisig format. Never throws - malformed JSON, bad
     * key versions, and broken descriptors all return null - several callers
     * invoke this during Compose composition where an exception crashes the app.
     */
    fun parse(input: String): MultisigWalletConfig? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null

        return runCatching {
            if (trimmed.startsWith("{")) {
                parseJson(trimmed)?.let { return@runCatching it }
            }
            // Real BIP-129 descriptor records must be handled before the generic
            // descriptor parser (their `/**` template is not a concrete descriptor).
            if (trimmed.startsWith("BSMS 1.0", ignoreCase = true)) {
                parseBsmsDescriptorRecord(trimmed)?.let { return@runCatching it }
            }
            parseDescriptorInput(trimmed) ?: parseBsms(trimmed)
        }.getOrNull()
    }

    fun normalizeDescriptorPair(input: String): Pair<String, String>? =
        parseDescriptorPair(input)?.let { (external, internal) ->
            normalizeDescriptor(external) to normalizeDescriptor(internal)
        }

    /**
     * Build a quorum config from already-collected cosigners (multisig wizard).
     * Returns null when the threshold/size cannot form a valid quorum or any two
     * cosigners share an extended public key.
     */
    fun buildConfig(
        name: String?,
        threshold: Int,
        scriptType: MultisigScriptType,
        cosigners: List<MultisigCosigner>,
        sorted: Boolean = true,
    ): MultisigWalletConfig? =
        fromCosigners(
            threshold = threshold,
            scriptType = scriptType,
            sorted = sorted,
            cosigners = cosigners,
            name = name,
            sourceFormat = "wizard",
        )

    private fun parseJson(json: String): MultisigWalletConfig? {
        val obj = JSONObject(json)
        parseJsonDescriptor(obj)?.let { return it }
        parseCaravan(obj)?.let { return it }
        parseKeystoreJson(obj)?.let { return it }
        return null
    }

    private fun parseJsonDescriptor(obj: JSONObject): MultisigWalletConfig? {
        val external =
            firstString(
                obj,
                "recv_descriptor",
                "receive_descriptor",
                "external_descriptor",
                "descriptor",
            ) ?: return null
        if (!isMultisigDescriptor(external)) return null

        val internal =
            firstString(
                obj,
                "change_descriptor",
                "internal_descriptor",
            )
        val (externalDescriptor, internalDescriptor) =
            if (!internal.isNullOrBlank()) {
                normalizeDescriptor(external) to normalizeDescriptor(internal)
            } else {
                deriveDescriptorPair(external)
            }

        return fromDescriptors(
            externalDescriptor = externalDescriptor,
            internalDescriptor = internalDescriptor,
            name = firstString(obj, "name", "label"),
            sourceFormat = "json-descriptor",
        )
    }

    private fun parseCaravan(obj: JSONObject): MultisigWalletConfig? {
        val quorum = obj.optJSONObject("quorum") ?: return null
        val required = quorum.optInt("requiredSigners", quorum.optInt("required", 0))
        val total = quorum.optInt("totalSigners", quorum.optInt("total", 0))
        if (required <= 0 || total <= 0) return null

        val keys = obj.optJSONArray("extendedPublicKeys") ?: obj.optJSONArray("keys") ?: return null
        val cosigners = mutableListOf<MultisigCosigner>()
        for (i in 0 until keys.length()) {
            val keyObj = keys.optJSONObject(i) ?: continue
            val xpub = firstString(keyObj, "xpub", "extendedPublicKey", "bip32Xpub") ?: continue
            val fingerprint = firstString(keyObj, "xfp", "fingerprint", "masterFingerprint") ?: "00000000"
            val path = normalizePath(firstString(keyObj, "bip32Path", "path", "derivationPath") ?: "m/48'/0'/0'/2'")
            cosigners.add(
                MultisigCosigner(
                    fingerprint = fingerprint.lowercase(),
                    derivationPath = path,
                    xpub = BitcoinUtils.convertToXpub(xpub),
                    label = firstString(keyObj, "name", "label"),
                ),
            )
        }
        if (cosigners.size != total) return null

        val scriptType = scriptTypeFromJson(firstString(obj, "addressType", "scriptType", "format"))
        val sorted = obj.optBoolean("sorted", true)
        return fromCosigners(
            threshold = required,
            scriptType = scriptType,
            sorted = sorted,
            cosigners = cosigners,
            name = firstString(obj, "name", "label"),
            sourceFormat = "caravan-json",
        )
    }

    private fun parseKeystoreJson(obj: JSONObject): MultisigWalletConfig? {
        val policyText = firstString(obj, "policy", "Policy")
        val policy = policyText?.let { policyRegex.find(it) }
        val threshold = obj.optInt("threshold", policy?.groupValues?.get(1)?.toIntOrNull() ?: 0)
        val keystores = obj.optJSONArray("keystores") ?: obj.optJSONArray("cosigners") ?: return null
        val cosigners = parseJsonCosigners(keystores)
        if (threshold <= 0 || cosigners.isEmpty()) return null

        return fromCosigners(
            threshold = threshold,
            scriptType = scriptTypeFromJson(firstString(obj, "script_type", "scriptType", "format")),
            sorted = firstString(obj, "policy_type", "policyType")?.contains("sorted", ignoreCase = true) ?: true,
            cosigners = cosigners,
            name = firstString(obj, "name", "label"),
            sourceFormat = "keystore-json",
        )
    }

    private fun parseJsonCosigners(array: JSONArray): List<MultisigCosigner> {
        val cosigners = mutableListOf<MultisigCosigner>()
        for (i in 0 until array.length()) {
            val keyObj = array.optJSONObject(i) ?: continue
            val xpub = firstString(keyObj, "xpub", "ExtPubKey", "extendedPublicKey") ?: continue
            val fingerprint = firstString(keyObj, "xfp", "fingerprint", "master_fingerprint", "MasterFingerprint") ?: "00000000"
            val path = normalizePath(firstString(keyObj, "derivation", "derivationPath", "path") ?: "m/48'/0'/0'/2'")
            cosigners.add(
                MultisigCosigner(
                    fingerprint = fingerprint.lowercase(),
                    derivationPath = path,
                    xpub = BitcoinUtils.convertToXpub(xpub),
                    label = firstString(keyObj, "label", "name"),
                ),
            )
        }
        return cosigners
    }

    private fun parseDescriptorInput(input: String): MultisigWalletConfig? {
        val (external, internal) = parseDescriptorPair(input) ?: return null
        return fromDescriptors(
            externalDescriptor = normalizeDescriptor(external),
            internalDescriptor = normalizeDescriptor(internal),
            name = null,
            sourceFormat = "descriptor",
        )
    }

    private fun parseDescriptorPair(input: String): Pair<String, String>? {
        val descriptors =
            input.lineSequence()
                .map { BitcoinUtils.stripDescriptorChecksum(it).trim() }
                .filter { isMultisigDescriptor(it) }
                .flatMap { descriptor ->
                    // Expand BIP389 multipath lines so two-line multipath pairs
                    // (and mixed multipath/split inputs) resolve to branches.
                    if (BitcoinUtils.isBip389Multipath(descriptor)) {
                        deriveDescriptorPair(descriptor).toList()
                    } else {
                        listOf(descriptor)
                    }
                }
                .toList()
        if (descriptors.isEmpty()) return null
        if (descriptors.size >= 2) {
            val external = descriptors.firstOrNull { it.contains("/0/*") } ?: descriptors[0]
            val internal = descriptors.firstOrNull { it.contains("/1/*") } ?: descriptors[1]
            return external to internal
        }
        return deriveDescriptorPair(descriptors.single())
    }

    /**
     * BIP-129 descriptor record - version, descriptor template with per-key branch
     * wildcards, path restrictions such as the receive/change pair, and the first address.
     */
    private fun parseBsmsDescriptorRecord(input: String): MultisigWalletConfig? {
        val lines = input.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.size < 2) return null
        if (!lines.first().equals("BSMS 1.0", ignoreCase = true)) return null
        val template = BitcoinUtils.stripDescriptorChecksum(lines[1])
        if (!isMultisigDescriptor(template)) return null

        val constraints =
            lines.getOrNull(2)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.startsWith("/") }
                .orEmpty()

        val pair =
            if (template.contains("/**")) {
                if (constraints.size < 2) return null
                val receive = constraints.firstOrNull { it == "/0/*" } ?: constraints[0]
                val change = constraints.firstOrNull { it == "/1/*" } ?: constraints[1]
                template.replace("/**", receive) to template.replace("/**", change)
            } else {
                deriveDescriptorPair(template)
            }

        return fromDescriptors(
            externalDescriptor = normalizeDescriptor(pair.first),
            internalDescriptor = normalizeDescriptor(pair.second),
            name = null,
            sourceFormat = "bsms",
        )
    }

    private fun parseBsms(input: String): MultisigWalletConfig? {
        val lines = input.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        val policy = lines.firstNotNullOfOrNull { line ->
            afterLabel(line, "Policy")?.let(policyRegex::find)
                ?: policyRegex.find(line)
        } ?: return null
        val threshold = policy.groupValues[1].toIntOrNull() ?: return null
        val total = policy.groupValues[2].toIntOrNull() ?: return null
        val derivation = lines.firstNotNullOfOrNull { line ->
            afterLabel(line, "Derivation")
        } ?: "m/48'/0'/0'/2'"
        val scriptType =
            scriptTypeFromJson(
                lines.firstNotNullOfOrNull { line ->
                    afterLabel(line, "Format")
                },
            )
        val name =
            lines.firstNotNullOfOrNull { line ->
                afterLabel(line, "Name")
            }
        val cosigners =
            lines.mapNotNull { line ->
                val match = keyLineRegex.find(line) ?: return@mapNotNull null
                MultisigCosigner(
                    fingerprint = match.groupValues[1].lowercase(),
                    derivationPath = normalizePath(derivation),
                    xpub = BitcoinUtils.convertToXpub(match.groupValues[2]),
                )
            }
        if (cosigners.size != total) return null

        return fromCosigners(
            threshold = threshold,
            scriptType = scriptType,
            sorted = true,
            cosigners = cosigners,
            name = name,
            sourceFormat = "bsms",
        )
    }

    private fun fromDescriptors(
        externalDescriptor: String,
        internalDescriptor: String,
        name: String?,
        sourceFormat: String,
    ): MultisigWalletConfig? {
        val scriptType = detectScriptType(externalDescriptor)
        if (scriptType == MultisigScriptType.P2TR) {
            // Only one Taproot shape is supported; anything else would need a
            // tree editor and a label for each recovery path.
            if (!TaprootMultisigPolicy.isSupportedDescriptor(externalDescriptor)) return null
            if (!TaprootMultisigPolicy.isSupportedDescriptor(internalDescriptor)) return null
        }
        val threshold = extractThreshold(externalDescriptor) ?: return null
        val total = extractTotalCosigners(externalDescriptor)
        if (threshold <= 0 || total < threshold || total <= 1) return null
        // A repeated key degrades the quorum (dup-key sortedmulti is
        // effectively a lower threshold) - reject instead of weakening.
        val cosigners = extractCosigners(externalDescriptor)
        if (cosigners.size != total || hasDuplicateKeys(cosigners)) return null
        // Fail closed - the change (internal) descriptor must mirror the receive
        // (external) descriptor - same policy, same key set, differing only in
        // branch (0 vs 1). Otherwise change outputs are silently routed away.
        if (!descriptorsMatch(externalDescriptor, internalDescriptor)) return null
        val sorted = externalDescriptor.contains("sortedmulti(", ignoreCase = true)
        if (scriptType == MultisigScriptType.P2TR && sorted) {
            // Miniscript 12.x (bdk 3.1.1) does not parse sortedmulti_a.
            return null
        }
        // Rebuild the pair from the parsed cosigners so BDK always receives a
        // canonical descriptor (normalized xpub versions, no stray whitespace or
        // stale checksum). Pasted exports vary by wallet and some variants that
        // parse fine here are rejected by BDK.
        val hasPrivateMaterial =
            externalDescriptor.contains("prv", ignoreCase = true) ||
                internalDescriptor.contains("prv", ignoreCase = true)
        if (!hasPrivateMaterial) {
            return fromCosigners(
                threshold = threshold,
                scriptType = scriptType,
                sorted = sorted,
                cosigners = cosigners,
                name = name,
                sourceFormat = sourceFormat,
            )
        }
        return MultisigWalletConfig(
            name = name,
            threshold = threshold,
            totalCosigners = total,
            scriptType = scriptType,
            isSorted = sorted,
            externalDescriptor = externalDescriptor,
            internalDescriptor = internalDescriptor,
            cosigners = cosigners,
            sourceFormat = sourceFormat,
        )
    }

    /**
     * Returns true when the internal (change) descriptor mirrors the external
     * (receive) descriptor - same threshold, same total, same script wrapper,
     * same sorted/unsorted policy, same cosigner set (fingerprint + path + xpub),
     * differing only in branch (0 vs 1). Never throws.
     */
    fun descriptorsMatch(externalDescriptor: String, internalDescriptor: String): Boolean {
        return runCatching {
            val externalThreshold = extractThreshold(externalDescriptor) ?: return false
            val internalThreshold = extractThreshold(internalDescriptor) ?: return false
            if (externalThreshold != internalThreshold) return false

            val externalTotal = extractTotalCosigners(externalDescriptor)
            val internalTotal = extractTotalCosigners(internalDescriptor)
            if (externalTotal != internalTotal) return false
            if (externalTotal < externalThreshold || externalTotal <= 1) return false

            if (detectScriptType(externalDescriptor) != detectScriptType(internalDescriptor)) return false
            if (detectScriptType(externalDescriptor) == MultisigScriptType.P2TR) {
                // Pins the NUMS internal key and the single-leaf multi_a shape on
                // both branches, so a change descriptor can never redirect funds
                // through a different tree.
                if (!TaprootMultisigPolicy.isSupportedDescriptor(externalDescriptor)) return false
                if (!TaprootMultisigPolicy.isSupportedDescriptor(internalDescriptor)) return false
            }

            val externalSorted = externalDescriptor.contains("sortedmulti(", ignoreCase = true)
            val internalSorted = internalDescriptor.contains("sortedmulti(", ignoreCase = true)
            if (externalSorted != internalSorted) return false

            val externalCosigners = extractCosigners(externalDescriptor)
            val internalCosigners = extractCosigners(internalDescriptor)
            if (externalCosigners.size != externalTotal || internalCosigners.size != internalTotal) return false

            val toTriple = { c: MultisigCosigner -> Triple(c.fingerprint, c.derivationPath, c.xpub) }
            if (externalSorted) {
                if (externalCosigners.map(toTriple).toSet() != internalCosigners.map(toTriple).toSet()) return false
            } else {
                if (externalCosigners.map(toTriple) != internalCosigners.map(toTriple)) return false
            }

            // Branch markers must be disjoint - external on /0/*, internal on /1/*.
            val externalHas0 = externalDescriptor.contains("/0/*")
            val externalHas1 = externalDescriptor.contains("/1/*")
            val internalHas0 = internalDescriptor.contains("/0/*")
            val internalHas1 = internalDescriptor.contains("/1/*")
            if (!externalHas0 || externalHas1) return false
            if (!internalHas1 || internalHas0) return false

            true
        }.getOrDefault(false)
    }

    /**
     * True when two cosigners carry the same extended public key (after SLIP-132
     * version normalization). Duplicate keys degrade the quorum, so callers
     * reject the config instead of building a weaker wallet. Duplicate
     * fingerprints with distinct keys (same device, two accounts) are allowed.
     */
    private fun hasDuplicateKeys(cosigners: List<MultisigCosigner>): Boolean {
        val normalized =
            cosigners.map { cosigner ->
                runCatching { BitcoinUtils.convertToXpub(cosigner.xpub) }.getOrDefault(cosigner.xpub)
            }
        return normalized.size != normalized.toSet().size
    }

    /**
     * Replace every `[fingerprint/path]xprv...` key in [text] with the matching
     * `[fingerprint/path]xpub...` form (origins and branch suffixes preserved).
     * Returns null when any private key fails to decode. Never throws.
     */
    fun normalizePrivateKeysToPublic(text: String): String? {
        return runCatching {
            val matches = privateKeyOriginRegex.findAll(text).toList()
            if (matches.isEmpty()) return text
            var normalized = text
            matches.map { it.groupValues[3] }.toSet().forEach { xprv ->
                normalized = normalized.replace(xprv, ElectrumSeedUtil.xpubFromXprv(xprv))
            }
            normalized
        }.getOrNull()
    }

    /**
     * Returns true when a local-signer descriptor pair (already normalized to
     * public form) describes the SAME quorum as [config] - same threshold,
     * total, script wrapper, sorted policy, and same cosigner key set
     * (fingerprint + path + xpub, branch ignored). Guards the repository
     * override path so signer material from a different wallet can never
     * silently redefine the wallet's addresses. Never throws.
     */
    fun overrideMatchesConfig(
        externalDescriptor: String,
        internalDescriptor: String,
        config: MultisigWalletConfig,
    ): Boolean {
        return runCatching {
            if (!descriptorsMatch(externalDescriptor, internalDescriptor)) return false
            val threshold = extractThreshold(externalDescriptor) ?: return false
            if (threshold != config.threshold) return false
            if (extractTotalCosigners(externalDescriptor) != config.totalCosigners) return false
            if (detectScriptType(externalDescriptor) != config.scriptType) return false
            val sorted = externalDescriptor.contains("sortedmulti(", ignoreCase = true)
            // Taproot is always multi_a regardless of the stored flag.
            if (config.scriptType != MultisigScriptType.P2TR && sorted != config.isSorted) return false

            val toTriple = { c: MultisigCosigner -> Triple(c.fingerprint, c.derivationPath, c.xpub) }
            val overrideKeys = extractCosigners(externalDescriptor).map(toTriple)
            val configKeys =
                config.cosigners.map { cosigner ->
                    Triple(
                        cosigner.fingerprint.lowercase(),
                        normalizePath(cosigner.derivationPath),
                        runCatching { BitcoinUtils.convertToXpub(cosigner.xpub) }.getOrDefault(cosigner.xpub),
                    )
                }
            if (overrideKeys.size != config.totalCosigners || configKeys.size != config.totalCosigners) return false
            if (sorted) {
                overrideKeys.toSet() == configKeys.toSet()
            } else {
                overrideKeys == configKeys
            }
        }.getOrDefault(false)
    }

    private val privateKeyOriginRegex =
        Regex("""\[([0-9a-fA-F]{8})/([^]]+)]((?:[xyz]prv)[1-9A-HJ-NP-Za-km-z]+)""")

    /**
     * Fingerprints (lowercased) of every `[fingerprint/path]xprv...` origin in
     * [text] - i.e. the cosigner slots backed by private key material. Never
     * throws; returns an empty set when there is no private key material.
     */
    fun privateKeyFingerprints(text: String): Set<String> {
        return runCatching {
            privateKeyOriginRegex.findAll(text).map { it.groupValues[1].lowercase() }.toSet()
        }.getOrDefault(emptySet())
    }

    /**
     * True when [xprv] derives to [expectedXpub] (SLIP-132 versions normalized).
     * Proves a pasted origin-xprv belongs to the listed cosigner instead of
     * trusting the fingerprint string alone. Never throws.
     */
    fun localXprvMatchesCosigner(xprv: String, expectedXpub: String): Boolean {
        return runCatching {
            val derived = ElectrumSeedUtil.xpubFromXprv(xprv)
            val expected = BitcoinUtils.convertToXpub(expectedXpub.trim())
            derived.equals(expected, ignoreCase = true)
        }.getOrDefault(false)
    }

    private fun fromCosigners(
        threshold: Int,
        scriptType: MultisigScriptType,
        sorted: Boolean,
        cosigners: List<MultisigCosigner>,
        name: String?,
        sourceFormat: String,
    ): MultisigWalletConfig? {
        if (threshold <= 0 || cosigners.size < threshold || cosigners.size <= 1) return null
        if (hasDuplicateKeys(cosigners)) return null
        // Tapscript stays in cosigner order: multi_a, never sortedmulti_a.
        val useSorted = sorted && scriptType != MultisigScriptType.P2TR
        val functionName = TaprootMultisigPolicy.multisigFunction(useSorted, scriptType)
        val externalKeys = cosigners.joinToString(",") { it.keyExpression(branch = 0) }
        val internalKeys = cosigners.joinToString(",") { it.keyExpression(branch = 1) }
        val externalInner = "$functionName($threshold,$externalKeys)"
        val internalInner = "$functionName($threshold,$internalKeys)"
        val external = wrapMultisig(externalInner, scriptType)
        val internal = wrapMultisig(internalInner, scriptType)
        return MultisigWalletConfig(
            name = name,
            threshold = threshold,
            totalCosigners = cosigners.size,
            scriptType = scriptType,
            isSorted = useSorted,
            externalDescriptor = external,
            internalDescriptor = internal,
            cosigners = cosigners,
            sourceFormat = sourceFormat,
        )
    }

    private fun MultisigCosigner.keyExpression(branch: Int): String =
        "[${fingerprint.lowercase()}/${normalizePath(derivationPath)}]${BitcoinUtils.convertToXpub(xpub)}/$branch/*"

    private fun wrapMultisig(inner: String, scriptType: MultisigScriptType): String =
        TaprootMultisigPolicy.wrap(inner, scriptType)

    private fun deriveDescriptorPair(descriptor: String): Pair<String, String> {
        val normalized = normalizeDescriptor(descriptor)
        if (BitcoinUtils.isBip389Multipath(normalized)) {
            return normalized.replace("<1;0>", "0").replace("<0;1>", "0") to
                normalized.replace("<1;0>", "1").replace("<0;1>", "1")
        }
        return when {
            normalized.contains("/0/*") -> normalized to normalized.replace("/0/*", "/1/*")
            normalized.contains("/1/*") -> normalized.replace("/1/*", "/0/*") to normalized
            else -> {
                val keys = extendedKeyRegex.findAll(normalized).map { it.value }.toList()
                val external = keys.fold(normalized) { acc, key -> acc.replace(key, "$key/0/*") }
                val internal = keys.fold(normalized) { acc, key -> acc.replace(key, "$key/1/*") }
                external to internal
            }
        }
    }

    private fun normalizeDescriptor(descriptor: String): String {
        var normalized = BitcoinUtils.stripDescriptorChecksum(descriptor).trim()
        xpubRegex.findAll(normalized).map { it.value }.toSet().forEach { key ->
            normalized = normalized.replace(key, BitcoinUtils.convertToXpub(key))
        }
        return normalized
    }

    private fun isMultisigDescriptor(value: String): Boolean {
        val trimmed = BitcoinUtils.stripDescriptorChecksum(value).trim()
        if (!descriptorPrefixRegex.containsMatchIn(trimmed)) return false
        return trimmed.contains("multi_a(", ignoreCase = true) ||
            trimmed.contains("sortedmulti_a(", ignoreCase = true) ||
            trimmed.contains("multi(", ignoreCase = true) ||
            trimmed.contains("sortedmulti(", ignoreCase = true)
    }

    private fun extractThreshold(descriptor: String): Int? =
        Regex("""(?:sortedmulti_a|multi_a|sortedmulti|multi)\s*\(\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(descriptor)
            ?.groupValues
            ?.get(1)
            ?.toIntOrNull()

    private fun extractTotalCosigners(descriptor: String): Int =
        extendedKeyRegex.findAll(descriptor).count()

    private fun extractCosigners(descriptor: String): List<MultisigCosigner> {
        val cosignerRegex = Regex("""\[([0-9a-fA-F]{8})/([^]]+)]([xyzYZ]pub[1-9A-HJ-NP-Za-km-z]+)""")
        return cosignerRegex.findAll(descriptor).map { match ->
            MultisigCosigner(
                fingerprint = match.groupValues[1].lowercase(),
                derivationPath = normalizePath(match.groupValues[2]),
                xpub = BitcoinUtils.convertToXpub(match.groupValues[3]),
            )
        }.toList()
    }

    private fun detectScriptType(descriptor: String): MultisigScriptType {
        val trimmed = descriptor.trim().lowercase()
        return when {
            trimmed.startsWith("tr(") -> MultisigScriptType.P2TR
            trimmed.startsWith("sh(wsh(") -> MultisigScriptType.P2SH_P2WSH
            trimmed.startsWith("sh(") -> MultisigScriptType.P2SH
            else -> MultisigScriptType.P2WSH
        }
    }

    private fun scriptTypeFromJson(value: String?): MultisigScriptType {
        val normalized = value?.uppercase()?.replace("-", "_") ?: return MultisigScriptType.P2WSH
        return when {
            normalized.contains("P2TR") || normalized.contains("TAPROOT") ->
                MultisigScriptType.P2TR
            normalized.contains("P2SH_P2WSH") || normalized.contains("NESTED") ->
                MultisigScriptType.P2SH_P2WSH
            normalized.contains("P2SH") || normalized.contains("LEGACY") ->
                MultisigScriptType.P2SH
            else -> MultisigScriptType.P2WSH
        }
    }

    private fun normalizePath(path: String): String =
        path.trim().removePrefix("m/").removePrefix("/")

    private fun firstString(
        obj: JSONObject,
        vararg keys: String,
    ): String? {
        for (key in keys) {
            if (obj.has(key)) {
                val value = obj.optString(key, "").trim()
                if (value.isNotBlank()) return value
            }
        }
        return null
    }

    private fun afterLabel(
        line: String,
        label: String,
    ): String? {
        val prefix = "$label:"
        if (!line.startsWith(prefix, ignoreCase = true)) return null
        return line.substring(prefix.length).trim().ifBlank { null }
    }

    /**
     * Extracts cosigner lines (`fingerprint - xpub`) from a single scanned QR payload.
     * Supports BSMS key lines, full multisig configs, key-origin strings, and descriptors.
     */
    /** Never throws - called from QR scanner callbacks; bad input yields an empty list. */
    fun parseCosignerScanLines(input: String): List<String> {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return emptyList()

        return runCatching { parseCosignerScanLinesUnsafe(trimmed) }.getOrDefault(emptyList())
    }

    private fun parseCosignerScanLinesUnsafe(trimmed: String): List<String> {
        parse(trimmed)?.cosigners?.takeIf { it.isNotEmpty() }?.let { cosigners ->
            return cosigners.map { cosigner -> cosigner.toScanLine() }
        }

        val lines =
            trimmed.lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toList()
        val keyLines = lines.mapNotNull { line -> keyLineRegex.find(line)?.toScanLine() }
        if (keyLines.isNotEmpty()) return keyLines.distinctBy { it.substringBefore(':').trim() }

        descriptorCosignerRegex.findAll(trimmed).map { it.toScanLine() }.toList()
            .takeIf { it.isNotEmpty() }
            ?.let { return it.distinctBy { line -> line.substringBefore(':').trim() } }

        return emptyList()
    }

    private fun MatchResult.toScanLine(): String =
        "${groupValues[1].lowercase()}: ${BitcoinUtils.convertToXpub(groupValues[2])}"

    private val descriptorCosignerRegex =
        Regex("""\[([0-9a-fA-F]{8})/[^]]+]([xyzYZ]pub[1-9A-HJ-NP-Za-km-z]+)""")
}

private fun MultisigCosigner.toScanLine(): String = "$fingerprint: ${BitcoinUtils.convertToXpub(xpub)}"
