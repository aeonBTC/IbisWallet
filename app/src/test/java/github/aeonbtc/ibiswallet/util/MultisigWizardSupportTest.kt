package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.MultisigScriptType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class MultisigWizardSupportTest : FunSpec({
    val mnemonicA =
        "abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon about"
    val mnemonicB =
        "legal winner thank year wave sausage worth useful legal winner thank yellow"
    val mnemonicC =
        "letter advice cage absurd amount doctor acoustic avoid letter advice cage above"

    fun key(
        mnemonic: String,
        scriptType: MultisigScriptType = MultisigScriptType.P2WSH,
        account: Int = 0,
        passphrase: String? = null,
    ): MultisigWizardSupport.CosignerKey {
        val seed = ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, passphrase)
        val path = "m/" + MultisigWizardSupport.defaultDerivationPath(scriptType, account)
        val xprv = ElectrumSeedUtil.deriveXprv(seed, path)
        return MultisigWizardSupport.CosignerKey(
            fingerprint = ElectrumSeedUtil.computeMasterFingerprint(seed),
            derivationPath = MultisigWizardSupport.normalizePath(path),
            xpub = ElectrumSeedUtil.xpubFromXprv(xprv),
            xprv = xprv,
        )
    }

    context("derivation paths") {
        test("P2WSH uses the BIP48 2' account") {
            MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH) shouldBe "48'/0'/0'/2'"
        }

        test("P2SH-P2WSH uses the BIP48 1' account and account index") {
            MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2SH_P2WSH, account = 3) shouldBe
                "48'/0'/3'/1'"
        }

        test("Taproot uses the BIP87 account path with no script index") {
            MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2TR) shouldBe "87'/0'/0'"
            MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2TR, account = 2) shouldBe "87'/0'/2'"
            MultisigWizardSupport.expectedScriptIndex(MultisigScriptType.P2TR) shouldBe null
        }

        test("Taproot path check accepts BIP87 and the BIP48 3' index, and rejects SegWit") {
            MultisigWizardSupport.pathMatchesScriptType("87'/0'/0'", MultisigScriptType.P2TR) shouldBe true
            MultisigWizardSupport.pathMatchesScriptType("48'/0'/0'/3'", MultisigScriptType.P2TR) shouldBe true
            MultisigWizardSupport.pathMatchesScriptType("48'/0'/0'/2'", MultisigScriptType.P2TR) shouldBe false
        }

        test("key derivation stores a normalized path and matching xpub") {
            val derived = key(mnemonicA)
            derived.derivationPath shouldBe "48'/0'/0'/2'"
            ElectrumSeedUtil.xpubFromXprv(derived.xprv) shouldBe derived.xpub
            derived.fingerprint shouldBe ElectrumSeedUtil.computeMasterFingerprint(
                ElectrumSeedUtil.bip39MnemonicToSeed(mnemonicA),
            )
        }

        test("passphrase changes the derived key") {
            key(mnemonicA).xpub shouldNotBe key(mnemonicA, passphrase = "extra").xpub
        }

        test("rejects an incomplete seed before BIP39 parsing") {
            MultisigWizardSupport.keyFromMnemonic(
                "abandon abandon abandon",
                null,
                MultisigScriptType.P2WSH,
            ) shouldBe null
        }
    }

    context("external cosigner parsing") {
        test("parses origin-prefixed cosigner lines with their path") {
            val cosigner = key(mnemonicA)
            val parsed =
                MultisigWizardSupport.parseExternalCosigners(
                    "[${cosigner.fingerprint}/48'/0'/0'/2']${cosigner.xpub}",
                    MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH),
                )
            parsed.size shouldBe 1
            parsed.first().fingerprint shouldBe cosigner.fingerprint
            parsed.first().derivationPath shouldBe "48'/0'/0'/2'"
            parsed.first().xpub shouldBe cosigner.xpub
        }

        test("bare fingerprint - xpub falls back to the selected script path") {
            val cosigner = key(mnemonicA, MultisigScriptType.P2SH_P2WSH)
            val parsed =
                MultisigWizardSupport.parseExternalCosigners(
                    "${cosigner.fingerprint}: ${cosigner.xpub}",
                    MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2SH_P2WSH),
                )
            parsed.single().derivationPath shouldBe "48'/0'/0'/1'"
        }

        test("parses a full descriptor input and preserves per-key paths") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val text =
                "wsh(sortedmulti(1,[${a.fingerprint}/48'/0'/0'/2']${a.xpub}/0/*," +
                    "[${b.fingerprint}/48'/0'/0'/2']${b.xpub}/0/*))"
            val parsed =
                MultisigWizardSupport.parseExternalCosigners(
                    text,
                    MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH),
                )
            parsed.map { it.fingerprint }.toSet() shouldBe setOf(a.fingerprint, b.fingerprint)
        }

        test("returns empty for unrelated text") {
            MultisigWizardSupport.parseExternalCosigners(
                "hello world",
                MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH),
            ) shouldBe emptyList()
        }
    }

    context("quorum building") {
        test("builds a sorted P2WSH quorum that round-trips through the parser") {
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Treasury",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(key(mnemonicA), key(mnemonicB), key(mnemonicC)).map { it.toCosigner() },
                )!!
            config.threshold shouldBe 2
            config.totalCosigners shouldBe 3
            config.scriptType shouldBe MultisigScriptType.P2WSH
            config.isSorted shouldBe true
            MultisigWalletParser.parse(
                "${config.externalDescriptor}\n${config.internalDescriptor}",
            )?.policyLabel shouldBe config.policyLabel
        }

        test("builds a nested SegWit quorum") {
            val config =
                MultisigWizardSupport.buildConfig(
                    name = null,
                    threshold = 2,
                    scriptType = MultisigScriptType.P2SH_P2WSH,
                    cosigners = listOf(key(mnemonicA), key(mnemonicB), key(mnemonicC)).map { it.toCosigner() },
                )!!
            config.externalDescriptor.startsWith("sh(wsh(sortedmulti(2,") shouldBe true
            MultisigWalletParser.descriptorsMatch(config.externalDescriptor, config.internalDescriptor) shouldBe true
        }

        test("builds a taproot multi_a quorum with the NUMS internal key") {
            val cosigners =
                listOf(mnemonicA, mnemonicB, mnemonicC)
                    .map { key(it, MultisigScriptType.P2TR).toCosigner() }
            val config =
                MultisigWizardSupport.buildConfig("Tap", 2, MultisigScriptType.P2TR, cosigners)!!
            config.isSorted shouldBe false
            config.externalDescriptor.startsWith(
                "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},multi_a(2,",
            ) shouldBe true
            MultisigWalletParser.parse(
                "${config.externalDescriptor}\n${config.internalDescriptor}",
            )?.policyLabel shouldBe "2-of-3 P2TR"
        }

        test("taproot keys stay in cosigner order") {
            val a = key(mnemonicA, MultisigScriptType.P2TR).toCosigner()
            val b = key(mnemonicB, MultisigScriptType.P2TR).toCosigner()
            val c = key(mnemonicC, MultisigScriptType.P2TR).toCosigner()
            val sortedConfig =
                MultisigWizardSupport.buildConfig(null, 2, MultisigScriptType.P2TR, listOf(c, a, b))!!
            (sortedConfig.externalDescriptor.indexOf(c.xpub) <
                sortedConfig.externalDescriptor.indexOf(a.xpub)) shouldBe true
        }

        test("bsms is produced for taproot and segwit") {
            val taproot =
                MultisigWizardSupport.buildConfig(
                    null,
                    2,
                    MultisigScriptType.P2TR,
                    listOf(mnemonicA, mnemonicB, mnemonicC)
                        .map { key(it, MultisigScriptType.P2TR).toCosigner() },
                )!!
            MultisigWizardSupport.exportBsms(taproot, "bc1pexample") shouldNotBe null

            val segwit =
                MultisigWizardSupport.buildConfig(
                    null,
                    2,
                    MultisigScriptType.P2WSH,
                    listOf(mnemonicA, mnemonicB, mnemonicC).map { key(it).toCosigner() },
                )!!
            MultisigWizardSupport.exportBsms(segwit, "bc1qexample") shouldNotBe null
        }

        test("taproot stays multi_a even if isSorted is set") {
            val a = key(mnemonicA, MultisigScriptType.P2TR)
            val cosigners =
                listOf(mnemonicA, mnemonicB, mnemonicC)
                    .map { key(it, MultisigScriptType.P2TR).toCosigner() }
            val config =
                MultisigWizardSupport.buildConfig("Tap", 2, MultisigScriptType.P2TR, cosigners)!!
                    .copy(isSorted = true)
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, a)!!
            material.contains("multi_a(2,") shouldBe true
            material.contains("sortedmulti_a(") shouldBe false
            MultisigWizardSupport.exportBsms(config, "bc1pexample")!!
                .contains("sortedmulti_a(") shouldBe false
        }

        test("rejects duplicate keys") {
            val a = key(mnemonicA).toCosigner()
            MultisigWizardSupport.buildConfig(
                name = "Dup",
                threshold = 1,
                scriptType = MultisigScriptType.P2WSH,
                cosigners = listOf(a, a, key(mnemonicB).toCosigner()),
            ) shouldBe null
        }

        test("rejects a threshold larger than the cosigner count") {
            MultisigWizardSupport.buildConfig(
                name = "Bad",
                threshold = 3,
                scriptType = MultisigScriptType.P2WSH,
                cosigners = listOf(key(mnemonicA), key(mnemonicB)).map { it.toCosigner() },
            ) shouldBe null
        }

        test("warns on duplicate fingerprints and path mismatch") {
            val a = key(mnemonicA).toCosigner()
            val b = key(mnemonicB).toCosigner()
            MultisigWizardSupport.quorumWarnings(listOf(a, a.copy(xpub = b.xpub)), MultisigScriptType.P2WSH) shouldBe
                listOf(MultisigWizardSupport.QuorumWarning.DUPLICATE_FINGERPRINT)
            MultisigWizardSupport.quorumWarnings(
                listOf(key(mnemonicA, MultisigScriptType.P2SH_P2WSH).toCosigner()),
                MultisigScriptType.P2WSH,
            ) shouldBe listOf(MultisigWizardSupport.QuorumWarning.PATH_MISMATCH)
        }
    }

    context("local cosigner material") {
        test("replaces the local xpub with its xprv and stays quorum-bound") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val c = key(mnemonicC)
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Local",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(a.toCosigner(), b.toCosigner(), c.toCosigner()),
                )!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, a)!!
            material.contains(a.xprv) shouldBe true
            val normalized = MultisigWalletParser.normalizePrivateKeysToPublic(material)!!
            val (external, internal) = MultisigWalletParser.normalizeDescriptorPair(normalized)!!
            MultisigWalletParser.overrideMatchesConfig(external, internal, config) shouldBe true
        }

        test("rejects a key that does not belong to the quorum") {
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Local",
                    threshold = 1,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(key(mnemonicA), key(mnemonicB)).map { it.toCosigner() },
                )!!
            MultisigWizardSupport.buildLocalCosignerMaterial(
                config,
                key(mnemonicC),
            ) shouldBe null
        }

        test("taproot local material stays quorum-bound") {
            val a = key(mnemonicA, MultisigScriptType.P2TR)
            val cosigners =
                listOf(mnemonicA, mnemonicB, mnemonicC)
                    .map { key(it, MultisigScriptType.P2TR).toCosigner() }
            val config = MultisigWizardSupport.buildConfig("Tap", 2, MultisigScriptType.P2TR, cosigners)!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, a)!!
            material.startsWith("tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},multi_a(2,") shouldBe true
            val normalized = MultisigWalletParser.normalizePrivateKeysToPublic(material)!!
            val (external, internal) = MultisigWalletParser.normalizeDescriptorPair(normalized)!!
            MultisigWalletParser.overrideMatchesConfig(external, internal, config) shouldBe true
        }

        test("embeds every supplied cosigner key so the wallet signs on its own") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val c = key(mnemonicC)
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Multi",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(a.toCosigner(), b.toCosigner(), c.toCosigner()),
                )!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, listOf(a, b))!!
            material.contains(a.xprv) shouldBe true
            material.contains(b.xprv) shouldBe true
            material.contains(c.xprv) shouldBe false
            MultisigWalletParser.privateKeyFingerprints(material) shouldBe
                setOf(a.fingerprint, b.fingerprint)
            val normalized = MultisigWalletParser.normalizePrivateKeysToPublic(material)!!
            val (external, internal) = MultisigWalletParser.normalizeDescriptorPair(normalized)!!
            MultisigWalletParser.overrideMatchesConfig(external, internal, config) shouldBe true
        }

        test("one foreign key rejects the whole signing set instead of dropping it") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Multi",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(a.toCosigner(), b.toCosigner()),
                )!!
            MultisigWizardSupport.buildLocalCosignerMaterial(
                config,
                listOf(a, key(mnemonicC)),
            ) shouldBe null
        }

        test("resolveLocalKeys accepts several origin-prefixed xprv lines, all or nothing") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Multi",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(a.toCosigner(), b.toCosigner()),
                )!!
            val text =
                "[${a.fingerprint}/${a.derivationPath}]${a.xprv}\n" +
                    "[${b.fingerprint}/${b.derivationPath}]${b.xprv}"
            MultisigWizardSupport.resolveLocalKeys(text, null, config)
                .map { it.fingerprint }
                .toSet() shouldBe setOf(a.fingerprint, b.fingerprint)
            // One unreadable line rejects the whole input instead of attaching a partial set.
            MultisigWizardSupport.resolveLocalKeys(
                "[${a.fingerprint}/${a.derivationPath}]${a.xprv}\nnotakey",
                null,
                config,
            ) shouldBe emptyList()
        }
    }

    context("descriptor checksum") {
        test("matches the BIP380 test vector") {
            val descriptor =
                "sh(multi(2,[00000000/111'/222]xpub6ERApfZwUNrhLCkDtcHTcxd75RbzS1ed54G1LkBUHQVHQKqhMkhgbmJbZRkrgZw4" +
                    "koxb5JaHWkY4ALHY2grBGRjaDMzQLcgJvLJuZZvRcEL,xpub68NZiKmJWnxxS6aaHmn81bvJeTESw724CRDs6Hbucc" +
                    "FQN9Ku14VQrADWgqbhhTHBaohPX4CjNLf9fq9MYo6oDaPPLPxSb7gwQN3ih19Zm4Y/0))"
            MultisigWizardSupport.descriptorChecksum(descriptor) shouldBe "tjg09x5t"
            MultisigWizardSupport.withChecksum(descriptor) shouldBe "$descriptor#tjg09x5t"
        }

        test("strips an existing checksum before recomputing") {
            MultisigWizardSupport.withChecksum(
                "sh(multi(2,[00000000/111'/222]xpub6ERApfZwUNrhLCkDtcHTcxd75RbzS1ed54G1LkBUHQVHQKqhMkhgbmJbZRkrgZw4" +
                    "koxb5JaHWkY4ALHY2grBGRjaDMzQLcgJvLJuZZvRcEL,xpub68NZiKmJWnxxS6aaHmn81bvJeTESw724CRDs6Hbucc" +
                    "FQN9Ku14VQrADWgqbhhTHBaohPX4CjNLf9fq9MYo6oDaPPLPxSb7gwQN3ih19Zm4Y/0))#tjg09x5t",
            ).endsWith("#tjg09x5t") shouldBe true
        }

        test("returns null for characters outside the descriptor charset") {
            MultisigWizardSupport.descriptorChecksum("wsh(multi(1,\uD83D\uDE00))") shouldBe null
        }
    }

    context("audit regressions") {
        test("rejects a cosigner whose xpub fails Base58Check") {
            val good = key(mnemonicA)
            val typo = good.xpub.dropLast(1) + (if (good.xpub.last() == 'a') 'b' else 'a')
            MultisigWizardSupport.isValidPublicExtendedKey(good.xpub) shouldBe true
            MultisigWizardSupport.isValidPublicExtendedKey(typo) shouldBe false
            MultisigWizardSupport.parseExternalCosigners(
                "[${good.fingerprint}/48'/0'/0'/2']$typo",
                MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH),
            ) shouldBe emptyList()
        }

        test("rejects an xprv pasted into a cosigner slot") {
            val a = key(mnemonicA)
            MultisigWizardSupport.parseExternalCosigners(
                "[${a.fingerprint}/48'/0'/0'/2']${a.xprv}",
                MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH),
            ) shouldBe emptyList()
        }

        test("a config with one bad key is rejected whole, not silently shortened") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val typo = b.xpub.dropLast(1) + (if (b.xpub.last() == 'a') 'b' else 'a')
            val text =
                "wsh(sortedmulti(1,[${a.fingerprint}/48'/0'/0'/2']${a.xpub}/0/*," +
                    "[${b.fingerprint}/48'/0'/0'/2']$typo/0/*))"
            MultisigWizardSupport.parseExternalCosigners(
                text,
                MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH),
            ) shouldBe emptyList()
        }

        test("buildConfig rejects malformed fingerprint, path and key") {
            val a = key(mnemonicA).toCosigner()
            val b = key(mnemonicB).toCosigner()
            fun build(second: github.aeonbtc.ibiswallet.data.model.MultisigCosigner) =
                MultisigWizardSupport.buildConfig("n", 1, MultisigScriptType.P2WSH, listOf(a, second))
            build(b) shouldNotBe null
            build(b.copy(fingerprint = "zzzzzzzz")) shouldBe null
            build(b.copy(fingerprint = "ABCDEF12")) shouldBe null
            build(b.copy(derivationPath = "48'/0'/x/2'")) shouldBe null
            build(b.copy(derivationPath = "48'/0'/0'/2'/0/*")) shouldBe null
            build(b.copy(xpub = "xpub661MyMwAqRbcF1aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")) shouldBe null
        }

        test("account index is range checked instead of silently clamped") {
            MultisigWizardSupport.keyFromMnemonic(
                "abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon about",
                null,
                MultisigScriptType.P2WSH,
                account = MultisigWizardSupport.MAX_COSIGNER_ACCOUNT + 1,
            ) shouldBe null
            runCatching { MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2WSH, -1) }
                .isFailure shouldBe true
        }

        test("local signer binds to its own slot when two slots share a fingerprint") {
            val account0 = key(mnemonicA, account = 0)
            val account1 = key(mnemonicA, account = 1)
            val other = key(mnemonicB)
            val config =
                MultisigWizardSupport.buildConfig(
                    name = "Shared fp",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners = listOf(account0.toCosigner(), account1.toCosigner(), other.toCosigner()),
                )!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, account1)!!
            // Only the account-1 slot may be replaced by its xprv; account-0 must stay public.
            material.contains(account1.xprv) shouldBe true
            material.contains(account0.xprv) shouldBe false
            material.contains(account0.xpub) shouldBe true
            val normalized = MultisigWalletParser.normalizePrivateKeysToPublic(material)!!
            val (external, internal) = MultisigWalletParser.normalizeDescriptorPair(normalized)!!
            MultisigWalletParser.overrideMatchesConfig(external, internal, config) shouldBe true
        }

        test("secrets never appear in toString") {
            val a = key(mnemonicA)
            a.toString().contains(a.xprv) shouldBe false
        }

        test("mnemonic input is normalized for case and whitespace") {
            MultisigWizardSupport.normalizeMnemonicInput("  Abandon   ABANDON\nabout ") shouldBe
                "abandon abandon about"
        }
    }

    context("quorum export") {
        fun sample(scriptType: MultisigScriptType = MultisigScriptType.P2WSH) =
            MultisigWizardSupport.buildConfig(
                name = "Export me",
                threshold = 2,
                scriptType = scriptType,
                cosigners = listOf(mnemonicA, mnemonicB, mnemonicC).map { key(it, scriptType).toCosigner() },
            )!!

        val firstAddress = "bc1qtestfirstaddress"

        test("BSMS export is a BIP-129 descriptor record") {
            val config = sample()
            val text = MultisigWizardSupport.exportBsms(config, firstAddress)!!
            val lines = text.lines()
            lines[0] shouldBe "BSMS 1.0"
            lines[1].startsWith("wsh(sortedmulti(2,") shouldBe true
            lines[1].contains("/**") shouldBe true
            lines[2] shouldBe "/0/*,/1/*"
            lines[3] shouldBe firstAddress
        }

        test("BSMS export re-imports to the identical quorum") {
            val config = sample()
            val parsed = MultisigWalletParser.parse(MultisigWizardSupport.exportBsms(config, firstAddress)!!)!!
            parsed.externalDescriptor shouldBe config.externalDescriptor
            parsed.internalDescriptor shouldBe config.internalDescriptor
            parsed.threshold shouldBe 2
        }

        test("BSMS export carries the nested script type through") {
            val config = sample(MultisigScriptType.P2SH_P2WSH)
            val parsed = MultisigWalletParser.parse(MultisigWizardSupport.exportBsms(config, firstAddress)!!)!!
            parsed.scriptType shouldBe MultisigScriptType.P2SH_P2WSH
            parsed.externalDescriptor shouldBe config.externalDescriptor
        }

        test("BSMS export needs a first address") {
            MultisigWizardSupport.exportBsms(sample(), null) shouldBe null
            MultisigWizardSupport.exportBsms(sample(), " ") shouldBe null
        }

        test("Caravan export re-imports to the identical quorum") {
            val config = sample()
            val parsed = MultisigWalletParser.parse(MultisigWizardSupport.exportCaravanJson(config)!!)!!
            parsed.externalDescriptor shouldBe config.externalDescriptor
            parsed.internalDescriptor shouldBe config.internalDescriptor
        }

        test("Caravan export uses the underscore nested address type") {
            val config = sample(MultisigScriptType.P2SH_P2WSH)
            val json = MultisigWizardSupport.exportCaravanJson(config)!!
            json.contains("\"addressType\": \"P2SH_P2WSH\"") shouldBe true
            MultisigWalletParser.parse(json)!!.scriptType shouldBe MultisigScriptType.P2SH_P2WSH
        }

        test("BSMS and Caravan keep mixed per-cosigner paths") {
            val mixed =
                MultisigWizardSupport.buildConfig(
                    name = "Mixed",
                    threshold = 2,
                    scriptType = MultisigScriptType.P2WSH,
                    cosigners =
                        listOf(
                            key(mnemonicA, account = 0).toCosigner(),
                            key(mnemonicB, account = 1).toCosigner(),
                        ),
                )!!
            val bsms = MultisigWizardSupport.exportBsms(mixed, firstAddress)!!
            bsms.lines()[1].contains("/48'/0'/1'/2'") shouldBe true
            MultisigWalletParser.parse(bsms)!!.externalDescriptor shouldBe mixed.externalDescriptor
            MultisigWalletParser.parse(MultisigWizardSupport.exportCaravanJson(mixed)!!)!!
                .externalDescriptor shouldBe mixed.externalDescriptor
        }
    }

    context("resolveLocalKey (import screen)") {
        val a = key(mnemonicA)
        val b = key(mnemonicB)
        val c = key(mnemonicC)
        val config =
            MultisigWizardSupport.buildConfig(
                "Import",
                2,
                MultisigScriptType.P2WSH,
                listOf(a, b, c).map { it.toCosigner() },
            )!!

        test("accepts an origin xprv that belongs to the quorum") {
            val resolved = MultisigWizardSupport.resolveLocalKey("[${a.fingerprint}/${a.derivationPath}]${a.xprv}", null, config)
            resolved shouldNotBe null
            MultisigWizardSupport.buildLocalCosignerMaterial(config, resolved!!) shouldNotBe null
        }

        test("an xprv for a different key under a quorum fingerprint is not bound") {
            val impostor = key(mnemonicC)
            val resolved =
                MultisigWizardSupport.resolveLocalKey(
                    "[${a.fingerprint}/${a.derivationPath}]${impostor.xprv}",
                    null,
                    config,
                )
            // Resolves to the impostor's real xpub, which is not in the quorum under that
            // fingerprint's slot, so the descriptor builder must refuse it.
            resolved?.let { MultisigWizardSupport.buildLocalCosignerMaterial(config, it.copy(fingerprint = a.fingerprint)) } shouldBe null
        }

        test("rejects garbage and invalid origin paths") {
            MultisigWizardSupport.resolveLocalKey("not a key", null, config) shouldBe null
            MultisigWizardSupport.resolveLocalKey("[${a.fingerprint}/48'/x']${a.xprv}", null, config) shouldBe null
            MultisigWizardSupport.resolveLocalKey("", null, config) shouldBe null
        }
    }

    context("generated cosigner (new signer) keys") {
        test("a generated signer contributes its xpub only; the quorum carries no foreign xprv") {
            val local = key(mnemonicA)
            val generated = key(mnemonicB)
            val config =
                MultisigWizardSupport.buildConfig(
                    "New signer",
                    2,
                    MultisigScriptType.P2WSH,
                    listOf(local, generated).map { it.toCosigner() },
                )!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, local)!!
            material.contains(local.xprv) shouldBe true
            material.contains(generated.xprv) shouldBe false
            config.externalDescriptor.contains("prv") shouldBe false
            config.internalDescriptor.contains("prv") shouldBe false
        }

        test("a generated signer's key cannot be bound as the local signer unless it is chosen") {
            val local = key(mnemonicA)
            val generated = key(mnemonicB)
            val config =
                MultisigWizardSupport.buildConfig(
                    "New signer",
                    2,
                    MultisigScriptType.P2WSH,
                    listOf(local, generated).map { it.toCosigner() },
                )!!
            // Only the xprv actually handed to the builder is ever embedded.
            MultisigWizardSupport.buildLocalCosignerMaterial(config, generated)!!
                .contains(local.xprv) shouldBe false
        }
    }

    context("legacy P2SH import") {
        val a = key(mnemonicA, MultisigScriptType.P2SH)
        val b = key(mnemonicB, MultisigScriptType.P2SH)
        val c = key(mnemonicC, MultisigScriptType.P2SH)

        test("uses the BIP48 0' account") {
            MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2SH) shouldBe "48'/0'/0'/0'"
            a.derivationPath shouldBe "48'/0'/0'/0'"
        }

        test("builds sh(sortedmulti) and round-trips through the parser") {
            val config =
                MultisigWizardSupport.buildConfig(
                    "Legacy",
                    2,
                    MultisigScriptType.P2SH,
                    listOf(a, b, c).map { it.toCosigner() },
                )!!
            config.externalDescriptor.startsWith("sh(sortedmulti(2,") shouldBe true
            val parsed =
                MultisigWalletParser.parse("${config.externalDescriptor}\n${config.internalDescriptor}")!!
            parsed.scriptType shouldBe MultisigScriptType.P2SH
            parsed.externalDescriptor shouldBe config.externalDescriptor
        }

        test("local cosigner material wraps sh(...)") {
            val config =
                MultisigWizardSupport.buildConfig(
                    "Legacy",
                    2,
                    MultisigScriptType.P2SH,
                    listOf(a, b, c).map { it.toCosigner() },
                )!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, a)!!
            material.startsWith("sh(sortedmulti(2,") shouldBe true
            material.contains(a.xprv) shouldBe true
            val normalized = MultisigWalletParser.normalizePrivateKeysToPublic(material)!!
            val (external, internal) = MultisigWalletParser.normalizeDescriptorPair(normalized)!!
            MultisigWalletParser.overrideMatchesConfig(external, internal, config) shouldBe true
        }

        test("BSMS and Caravan exports preserve P2SH") {
            val config =
                MultisigWizardSupport.buildConfig(
                    "Legacy",
                    2,
                    MultisigScriptType.P2SH,
                    listOf(a, b, c).map { it.toCosigner() },
                )!!
            val bsms = MultisigWizardSupport.exportBsms(config, "bc1qtestfirstaddress")!!
            bsms.lines()[1].startsWith("sh(sortedmulti(2,") shouldBe true
            MultisigWalletParser.parse(bsms)!!.scriptType shouldBe MultisigScriptType.P2SH
            val caravan = MultisigWalletParser.parse(MultisigWizardSupport.exportCaravanJson(config)!!)!!
            caravan.scriptType shouldBe MultisigScriptType.P2SH
            caravan.externalDescriptor shouldBe config.externalDescriptor
        }
    }

    context("unsorted multi preservation") {
        test("buildConfig can rebuild an unsorted multi() quorum") {
            val cosigners =
                listOf(mnemonicA, mnemonicB, mnemonicC).map {
                    key(it).toCosigner()
                }
            val config =
                MultisigWizardSupport.buildConfig("Unsorted", 2, MultisigScriptType.P2WSH, cosigners, sorted = false)!!
            config.isSorted shouldBe false
            config.externalDescriptor.startsWith("wsh(multi(2,") shouldBe true
            val parsed =
                MultisigWalletParser.parse("${config.externalDescriptor}\n${config.internalDescriptor}")!!
            parsed.isSorted shouldBe false
            parsed.externalDescriptor shouldBe config.externalDescriptor
        }

        test("unsorted local signer material keeps multi() and order") {
            val a = key(mnemonicA)
            val b = key(mnemonicB)
            val config =
                MultisigWizardSupport.buildConfig(
                    "Unsorted",
                    2,
                    MultisigScriptType.P2WSH,
                    listOf(a, b).map { it.toCosigner() },
                    sorted = false,
                )!!
            val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, a)!!
            material.contains("multi(2,") shouldBe true
            material.contains("sortedmulti(") shouldBe false
            val normalized = MultisigWalletParser.normalizePrivateKeysToPublic(material)!!
            val (external, internal) = MultisigWalletParser.normalizeDescriptorPair(normalized)!!
            MultisigWalletParser.overrideMatchesConfig(external, internal, config) shouldBe true
        }

        test("Caravan refuses unsorted multi() while BSMS keeps it") {
            val config =
                MultisigWizardSupport.buildConfig(
                    "Unsorted",
                    2,
                    MultisigScriptType.P2WSH,
                    listOf(mnemonicA, mnemonicB).map { key(it).toCosigner() },
                    sorted = false,
                )!!
            MultisigWizardSupport.exportCaravanJson(config) shouldBe null
            val bsms = MultisigWizardSupport.exportBsms(config, "bc1qtestfirstaddress")!!
            bsms.lines()[1].startsWith("wsh(multi(2,") shouldBe true
            MultisigWalletParser.parse(bsms)!!.isSorted shouldBe false
        }
    }

    context("multipath export for coordinators") {
        test("exports one BIP389 descriptor that parses back to the same quorum") {
            val config =
                MultisigWizardSupport.buildConfig(
                    "Export",
                    2,
                    MultisigScriptType.P2WSH,
                    listOf(mnemonicA, mnemonicB, mnemonicC).map { key(it).toCosigner() },
                )!!
            val text = MultisigWizardSupport.exportMultipathDescriptor(config)
            text.lines().size shouldBe 1
            text.contains("/<0;1>/*") shouldBe true
            val parsed = MultisigWalletParser.parse(text)!!
            parsed.externalDescriptor shouldBe config.externalDescriptor
            parsed.internalDescriptor shouldBe config.internalDescriptor
        }
    }
})