package github.aeonbtc.ibiswallet.data.model

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ArkEsploraPresetTest : FunSpec({

    test("pairs the rbitcoin.space preset with its onion mirror") {
        ArkEsploraPreset.onionVariantOf(ArkEsploraPreset.RBITCOIN_SPACE) shouldBe
            ArkEsploraPreset.RBITCOIN_ONION
    }

    test("resolves the clearnet preset behind an onion mirror") {
        ArkEsploraPreset.clearnetOf(ArkEsploraPreset.RBITCOIN_ONION) shouldBe
            ArkEsploraPreset.RBITCOIN_SPACE
    }

    test("matches a stored onion URL that carries a trailing slash") {
        ArkEsploraPreset.match("${ArkDefaults.ESPLORA_RBITCOIN_ONION}/") shouldBe
            ArkEsploraPreset.RBITCOIN_ONION
    }

    test("keeps the Esplora base on the /api path") {
        ArkDefaults.ESPLORA_RBITCOIN shouldBe "https://rbitcoin.space/api"
    }

    test("lists only clearnet presets in the picker") {
        ArkEsploraPreset.entries
            .filterNot { it.isOnionVariant }
            .map { it.id } shouldBe
            listOf("second_tech", "mempool_space", "rbitcoin_space")
    }

    test("clearnet fallbacks stay mainnet Esplora bases") {
        ArkDefaults.ESPLORA_FALLBACKS shouldBe
            listOf(
                ArkDefaults.ESPLORA_ADDRESS,
                ArkDefaults.ESPLORA_MEMPOOL_SPACE,
                ArkDefaults.ESPLORA_RBITCOIN,
            )
    }
})
