package github.aeonbtc.ibiswallet.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ArkExplorerTest : FunSpec({
    val txid = "a".repeat(64)

    test("builds a Bark VTXO page from a canonical id") {
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "$txid:3") shouldBe
            "https://rbitcoin.space/ark/bark/vtxo/$txid:3"
    }

    test("normalizes the txid case and the vout") {
        ArkExplorer.normalizeVtxoId("${txid.uppercase()}:007") shouldBe "$txid:7"
    }

    test("trims surrounding whitespace") {
        ArkExplorer.normalizeVtxoId("  $txid:1  ") shouldBe "$txid:1"
    }

    test("accepts a custom base and strips its trailing slash") {
        ArkExplorer.vtxoUrl("https://explorer.example.com/", "$txid:0") shouldBe
            "https://explorer.example.com/ark/bark/vtxo/$txid:0"
    }

    test("builds the onion page") {
        ArkExplorer.vtxoUrl(ArkExplorer.ONION_BASE_URL, "$txid:0") shouldBe
            "${ArkExplorer.ONION_BASE_URL}/ark/bark/vtxo/$txid:0"
    }

    test("rejects ids that are not a txid:vout outpoint") {
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, null) shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "") shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, txid) shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "${txid}_0") shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "${"a".repeat(63)}:0") shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "${"z".repeat(64)}:0") shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "$txid:-1") shouldBe null
        ArkExplorer.vtxoUrl(ArkExplorer.BASE_URL, "$txid:4294967296") shouldBe null
    }

    test("rejects a blank explorer base") {
        ArkExplorer.vtxoUrl("", "$txid:0") shouldBe null
        ArkExplorer.vtxoUrl(null, "$txid:0") shouldBe null
    }

    test("detects onion hosts") {
        ArkExplorer.isOnionUrl(ArkExplorer.ONION_BASE_URL) shouldBe true
        ArkExplorer.isOnionUrl("http://abcdefghijklmnop.onion/ark/bark/vtxo/$txid:0") shouldBe true
        ArkExplorer.isOnionUrl(ArkExplorer.BASE_URL) shouldBe false
    }
})
