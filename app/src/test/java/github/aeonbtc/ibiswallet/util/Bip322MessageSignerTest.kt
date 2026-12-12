package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.AddressType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.bitcoinj.base.BitcoinNetwork
import org.bitcoinj.base.LegacyAddress
import org.bitcoinj.base.ScriptType
import org.bitcoinj.base.SegwitAddress
import org.bitcoinj.crypto.ECKey
import org.bitcoinj.script.ScriptBuilder
import java.math.BigInteger

class Bip322MessageSignerTest : FunSpec({
    val privateKeyHex = "e8f32e723decf4051aefac8e2c93c9c5b214313817cdb01a1494b917c8436b35"
    val privateKey = privateKeyHex.hexToByteArray()
    val key = ECKey.fromPrivate(BigInteger(1, privateKey), true)
    val message = "Ibis wallet BIP322 round trip"

    fun addressFor(type: AddressType): String =
        when (type) {
            AddressType.LEGACY -> key.toAddress(ScriptType.P2PKH, BitcoinNetwork.MAINNET).toString()
            AddressType.SEGWIT -> key.toAddress(ScriptType.P2WPKH, BitcoinNetwork.MAINNET).toString()
            AddressType.TAPROOT -> {
                val outputPub = SilentPayment.compressedPublicKey(
                    SilentPayment.deriveTaprootOutputPrivateKey(privateKey),
                )
                SegwitAddress.fromProgram(
                    BitcoinNetwork.MAINNET,
                    1,
                    outputPub.copyOfRange(1, 33),
                ).toString()
            }
            AddressType.NESTED_SEGWIT -> {
                val redeem = ScriptBuilder.createP2WPKHOutputScript(key)
                val scriptHash = ScriptBuilder.createP2SHOutputScript(redeem).chunks()[1].data!!
                LegacyAddress.fromScriptHash(BitcoinNetwork.MAINNET, scriptHash).toString()
            }
        }

    context("sign and verify") {
        AddressType.entries.forEach { type ->
            test("round trips a ${type.name} proof") {
                val address = addressFor(type)
                val proof = Bip322MessageSigner.sign(privateKey, type, address, message)
                Bip322MessageSigner.verify(address, message, proof) shouldBe true
            }
        }

        test("reports the simple variant for P2WPKH") {
            val address = addressFor(AddressType.SEGWIT)
            val proof = Bip322MessageSigner.sign(privateKey, AddressType.SEGWIT, address, message)
            proof.startsWith(Bip322MessageSigner.SIMPLE_PREFIX) shouldBe true
            Bip322MessageSigner.verifyDetailed(address, message, proof).variant shouldBe
                Bip322MessageSigner.Variant.SIMPLE
        }

        test("reports the full variant for P2PKH") {
            val address = addressFor(AddressType.LEGACY)
            val proof = Bip322MessageSigner.sign(privateKey, AddressType.LEGACY, address, message)
            proof.startsWith(Bip322MessageSigner.FULL_PREFIX) shouldBe true
            Bip322MessageSigner.verifyDetailed(address, message, proof).variant shouldBe
                Bip322MessageSigner.Variant.FULL
        }
    }

    context("rejects invalid proofs") {
        test("rejects a tampered message") {
            val address = addressFor(AddressType.TAPROOT)
            val proof = Bip322MessageSigner.sign(privateKey, AddressType.TAPROOT, address, message)
            Bip322MessageSigner.verify(address, "$message ", proof) shouldBe false
        }

        test("rejects a proof checked against the wrong address") {
            val proof = Bip322MessageSigner.sign(
                privateKey,
                AddressType.SEGWIT,
                addressFor(AddressType.SEGWIT),
                message,
            )
            Bip322MessageSigner.verify(addressFor(AddressType.TAPROOT), message, proof) shouldBe false
        }

        test("rejects an empty proof") {
            Bip322MessageSigner.verify(addressFor(AddressType.SEGWIT), message, "") shouldBe false
        }

        test("rejects a malformed simple proof") {
            Bip322MessageSigner.verify(addressFor(AddressType.SEGWIT), message, "smp not-base64!!") shouldBe false
        }

        test("rejects a malformed full proof") {
            Bip322MessageSigner.verify(addressFor(AddressType.LEGACY), message, "ful not-base64!!") shouldBe false
        }
    }

    context("BIP137 compatibility") {
        test("accepts a pre-BIP322 legacy signature through the legacy fallback") {
            val address = addressFor(AddressType.SEGWIT)
            // Generated directly with bitcoinj: the app no longer signs BIP137.
            val legacy = key.signMessage(message, ScriptType.P2WPKH)
            Bip322MessageSigner.verifyDetailed(address, message, legacy).variant shouldBe
                Bip322MessageSigner.Variant.LEGACY
        }
    }
})
