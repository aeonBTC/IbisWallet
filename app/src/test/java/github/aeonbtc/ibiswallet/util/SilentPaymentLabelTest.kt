package github.aeonbtc.ibiswallet.util

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class SilentPaymentLabelTest : FunSpec({
    // Valid secp256k1 scalars.
    val scanPrivateKey = "0101010101010101010101010101010101010101010101010101010101010101".hexToByteArray()
    val spendPrivateKey = "0202020202020202020202020202020202020202020202020202020202020202".hexToByteArray()
    val scanPublicKey = SilentPayment.compressedPublicKey(scanPrivateKey)
    val spendPublicKey = SilentPayment.compressedPublicKey(spendPrivateKey)
    val keys =
        SilentPayment.ReceiverKeys(
            scanPrivateKey = scanPrivateKey,
            scanPublicKey = scanPublicKey,
            spendPrivateKey = spendPrivateKey,
            spendPublicKey = spendPublicKey,
            address = SilentPayment.encodeAddress(scanPublicKey, spendPublicKey),
        )
    val inputKeys =
        listOf(
            SilentPayment.InputKey(
                outpoint = "f4184fc596403b9d638783cf57adfe4c75c605f6356fbc91338530e9831e9e16:0",
                privateKey = "eadc78165ff1f8ea94ad7cfdc54990738a4c53f6b0507b42154201b8e5dff3b1".hexToByteArray(),
            ),
        )
    val outpoints = inputKeys.map { it.outpoint }

    fun senderOutputs(
        address: String,
        amount: ULong = 10_000uL,
    ): Pair<List<SilentPayment.TxOutput>, ByteArray> {
        val outputKeys = SilentPayment.createOutputKeys(inputKeys, listOf(address), outpoints)
        val outputs =
            outputKeys.map { key ->
                SilentPayment.TxOutput(
                    scriptPubKey = SilentPayment.taprootScriptPubKey(key.xOnlyPublicKey),
                    valueSats = amount,
                )
            }
        val tweakKey = SilentPayment.computeTweakKey(inputKeys, outpoints)
        return outputs to tweakKey
    }

    fun scan(
        outputs: List<SilentPayment.TxOutput>,
        tweakKey: ByteArray,
        labels: Map<Int, ByteArray> = emptyMap(),
    ) = SilentPayment.scanOutputs(
        tweakKey = tweakKey,
        scanPrivateKey = keys.scanPrivateKey,
        spendPrivateKey = keys.spendPrivateKey,
        spendPublicKey = keys.spendPublicKey,
        outputs = outputs,
        labels = labels,
    )

    context("labeled addresses") {
        test("label 1 derives an address different from the primary one") {
            val labeled = SilentPayment.labeledAddress(keys, 1)
            labeled shouldNotBe keys.address
            labeled.startsWith("sp1") shouldBe true
        }

        test("labels are deterministic and distinct") {
            SilentPayment.labeledAddress(keys, 1) shouldBe SilentPayment.labeledAddress(keys, 1)
            SilentPayment.labeledAddress(keys, 1) shouldNotBe SilentPayment.labeledAddress(keys, 2)
        }

        test("label 0 is reserved for change") {
            shouldThrow<IllegalArgumentException> { SilentPayment.labelTweakScalar(scanPrivateKey, 0) }
        }
    }

    context("scanning") {
        test("attributes a labeled payment to its label") {
            val labeledAddress = SilentPayment.labeledAddress(keys, 3)
            val (outputs, tweakKey) = senderOutputs(labeledAddress)
            val labels = mapOf(3 to SilentPayment.labeledSpendPublicKey(scanPrivateKey, spendPublicKey, 3))
            val found = scan(outputs, tweakKey, labels)
            found shouldHaveSize 1
            found.single().label shouldBe 3
            found.single().valueSats shouldBe 10_000uL
        }

        test("an unlabeled payment still has no label") {
            val (outputs, tweakKey) = senderOutputs(keys.address)
            val found = scan(outputs, tweakKey)
            found shouldHaveSize 1
            found.single().label shouldBe null
        }

        test("a labeled address is not found without its label") {
            val labeledAddress = SilentPayment.labeledAddress(keys, 2)
            val (outputs, tweakKey) = senderOutputs(labeledAddress)
            scan(outputs, tweakKey) shouldHaveSize 0
        }

        test("a labeled label cannot be found by a different label") {
            val labeledAddress = SilentPayment.labeledAddress(keys, 4)
            val (outputs, tweakKey) = senderOutputs(labeledAddress)
            val labels = mapOf(5 to SilentPayment.labeledSpendPublicKey(scanPrivateKey, spendPublicKey, 5))
            scan(outputs, tweakKey, labels) shouldHaveSize 0
        }
    }
})
