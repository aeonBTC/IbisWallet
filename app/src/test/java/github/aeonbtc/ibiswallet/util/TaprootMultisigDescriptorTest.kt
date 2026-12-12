package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.MultisigScriptType
import github.aeonbtc.ibiswallet.data.model.MultisigWalletConfig
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.bitcoindevkit.Descriptor
import org.bitcoindevkit.Network
import org.bitcoindevkit.NetworkKind

/**
 * Proves the pinned BDK/miniscript builds accept the only supported Taproot
 * policy and derive addresses for both branches.
 *
 * This used to live alone in androidTest because BDK's native library cannot
 * load on a desktop JVM (bdk-android ships ARM .so files only). It now lives
 * with every other test in test/: the parser round-trip is pure Kotlin and
 * runs everywhere, and the BDK-native assertions are enabled only when the
 * native library actually loads (e.g. bdk-jvm on the test classpath) -
 * otherwise they are disabled instead of failing with UnsatisfiedLinkError
 * or, for the sortedmulti_a rejection, passing vacuously because every
 * Descriptor construction fails.
 */
class TaprootMultisigDescriptorTest : FunSpec({
    val mnemonicA =
        "abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon abandon about"
    val mnemonicB =
        "legal winner thank year wave sausage worth useful legal winner thank yellow"
    val mnemonicC =
        "letter advice cage absurd amount doctor acoustic avoid letter advice cage above"

    // Pure-Kotlin equivalent of MultisigWizardSupport.keyFromMnemonic for these
    // known-valid phrases: keyFromMnemonic goes through BDK's Mnemonic, which
    // needs the native library the JVM unit tests cannot load.
    fun key(mnemonic: String): MultisigWizardSupport.CosignerKey {
        val seed = ElectrumSeedUtil.bip39MnemonicToSeed(mnemonic, null)
        val path = "m/" + MultisigWizardSupport.defaultDerivationPath(MultisigScriptType.P2TR)
        val xprv = ElectrumSeedUtil.deriveXprv(seed, path)
        return MultisigWizardSupport.CosignerKey(
            fingerprint = ElectrumSeedUtil.computeMasterFingerprint(seed),
            derivationPath = MultisigWizardSupport.normalizePath(path),
            xpub = ElectrumSeedUtil.xpubFromXprv(xprv),
            xprv = xprv,
        )
    }

    val config: MultisigWalletConfig =
        MultisigWizardSupport.buildConfig("Tap", 2, MultisigScriptType.P2TR,
            listOf(mnemonicA, mnemonicB, mnemonicC).map { key(it).toCosigner() })!!

    fun isNativeLoadFailure(error: Throwable): Boolean =
        generateSequence(error) { it.cause }.any { failure ->
            failure is UnsatisfiedLinkError ||
                failure is NoClassDefFoundError ||
                failure is ExceptionInInitializerError ||
                failure.javaClass.name.contains("NativeLibrary") ||
                failure.javaClass.name.contains("UnsatisfiedLink")
        }

    // A non-native failure means BDK loaded but rejected a valid descriptor:
    // keep the tests enabled so that surfaces as a test failure, not a skip.
    val bdkNativeAvailable = try {
        Descriptor(config.externalDescriptor, NetworkKind.MAIN).close()
        true
    } catch (error: Throwable) {
        !isNativeLoadFailure(error)
    }

    test("public descriptors derive taproot addresses").config(enabled = bdkNativeAvailable) {
        val addresses = MultisigWizardSupport.deriveAddressPreview(config)
        addresses.size shouldBe 4
        addresses.forEach { it.startsWith("bc1p") shouldBe true }
        addresses[0] shouldNotBe addresses[1]
        addresses[0] shouldNotBe addresses[3]
    }

    test("local signer material builds the same addresses").config(enabled = bdkNativeAvailable) {
        val localKey = key(mnemonicA)
        val material = MultisigWizardSupport.buildLocalCosignerMaterial(config, localKey)!!
        val publicAddresses = MultisigWizardSupport.deriveAddressPreview(config)

        val privatePair = material.lines()
        val privateExternal = Descriptor(privatePair[0], NetworkKind.MAIN)
        val privateInternal = Descriptor(privatePair[1], NetworkKind.MAIN)
        try {
            privateExternal.deriveAddress(0u, Network.BITCOIN).toString() shouldBe publicAddresses[0]
            privateInternal.deriveAddress(0u, Network.BITCOIN).toString() shouldBe publicAddresses[3]
        } finally {
            privateExternal.close()
            privateInternal.close()
        }
    }

    test("parser round-trips the public pair") {
        val parsed = MultisigWalletParser.parse(
            "${config.externalDescriptor}\n${config.internalDescriptor}",
        )!!
        parsed.scriptType shouldBe MultisigScriptType.P2TR
        parsed.threshold shouldBe 2
        parsed.totalCosigners shouldBe 3
    }

    test("bdk rejects sortedmulti_a").config(enabled = bdkNativeAvailable) {
        val keys =
            config.cosigners.joinToString(",") {
                "[${it.fingerprint}/${it.derivationPath}]${it.xpub}/0/*"
            }
        val descriptor = "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},sortedmulti_a(2,$keys))"
        val outcome = runCatching { Descriptor(descriptor, NetworkKind.MAIN) }
        outcome.isFailure shouldBe true
    }
})
