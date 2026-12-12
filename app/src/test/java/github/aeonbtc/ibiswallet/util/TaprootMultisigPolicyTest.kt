package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.MultisigScriptType
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith

class TaprootMultisigPolicyTest : FunSpec({
    val keyA = "[aaaaaaaa/87'/0'/0']xpub661MyMwAqRbcF1aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa/0/*"
    val keyB = "[bbbbbbbb/87'/0'/0']xpub661MyMwAqRbcF2bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb/0/*"

    test("wraps taproot with the NUMS internal key") {
        TaprootMultisigPolicy.wrap("multi_a(2,$keyA,$keyB)", MultisigScriptType.P2TR) shouldStartWith
            "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},multi_a(2,"
    }

    test("accepts the supported single leaf shape") {
        TaprootMultisigPolicy.isSupportedDescriptor(
            "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},multi_a(2,$keyA,$keyB))",
        ) shouldBe true
    }

    test("rejects sortedmulti_a") {
        TaprootMultisigPolicy.isSupportedDescriptor(
            "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},sortedmulti_a(2,$keyA,$keyB))",
        ) shouldBe false
    }

    test("rejects a script tree") {
        TaprootMultisigPolicy.isSupportedDescriptor(
            "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},{multi_a(2,$keyA,$keyB)})",
        ) shouldBe false
    }

    test("rejects trailing content after the leaf") {
        TaprootMultisigPolicy.isSupportedDescriptor(
            "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},multi_a(2,$keyA,$keyB),pk(abc))",
        ) shouldBe false
    }

    test("ignores the descriptor checksum") {
        TaprootMultisigPolicy.isSupportedDescriptor(
            "tr(${TaprootMultisigPolicy.NUMS_INTERNAL_KEY},multi_a(2,$keyA,$keyB))#abcdefgh",
        ) shouldBe true
    }

    test("a full quorum is heavier than a single signature") {
        (TaprootMultisigPolicy.inputWeightWU(1, 3) <
            TaprootMultisigPolicy.inputWeightWU(2, 3)) shouldBe true
        (TaprootMultisigPolicy.inputWeightWU(2, 3) <
            TaprootMultisigPolicy.inputWeightWU(3, 3)) shouldBe true
    }

    test("a tapscript input is heavier than a key path spend") {
        (BitcoinUtils.inputWeightWU(github.aeonbtc.ibiswallet.data.model.AddressType.TAPROOT) <
            TaprootMultisigPolicy.inputWeightWU(2, 3)) shouldBe true
    }
})
