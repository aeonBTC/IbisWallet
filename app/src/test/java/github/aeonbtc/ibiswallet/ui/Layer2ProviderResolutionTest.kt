package github.aeonbtc.ibiswallet.ui

import github.aeonbtc.ibiswallet.data.model.Layer2Provider
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class Layer2ProviderResolutionTest : FunSpec({

    fun resolve(
        walletId: String? = "w1",
        arkEnabled: Boolean = false,
        arkGlobalEnabled: Boolean = true,
        arkEligible: Boolean = true,
        lightningEnabled: Boolean = false,
        lightningGlobalEnabled: Boolean = true,
        sparkEnabled: Boolean = false,
        sparkGlobalEnabled: Boolean = true,
        liquidEnabled: Boolean = false,
        liquidGlobalEnabled: Boolean = true,
        liquidWatchOnly: Boolean = false,
        isWatchOnly: Boolean = false,
        isBip39Seed: Boolean = true,
    ): Layer2Provider = resolveActiveLayer2Provider(
        walletId = walletId,
        arkEnabled = arkEnabled,
        arkGlobalEnabled = arkGlobalEnabled,
        arkEligible = arkEligible,
        lightningEnabled = lightningEnabled,
        lightningGlobalEnabled = lightningGlobalEnabled,
        sparkEnabled = sparkEnabled,
        sparkGlobalEnabled = sparkGlobalEnabled,
        liquidEnabled = liquidEnabled,
        liquidGlobalEnabled = liquidGlobalEnabled,
        liquidWatchOnly = liquidWatchOnly,
        isWatchOnly = isWatchOnly,
        isBip39Seed = isBip39Seed,
    )

    context("resolveActiveLayer2Provider") {
        test("no wallet resolves to NONE") {
            resolve(walletId = null, arkEnabled = true, sparkEnabled = true) shouldBe Layer2Provider.NONE
        }

        test("priority is Ark over Lightning over Spark over Liquid") {
            resolve(arkEnabled = true, lightningEnabled = true, sparkEnabled = true, liquidEnabled = true) shouldBe
                Layer2Provider.ARK
            resolve(lightningEnabled = true, sparkEnabled = true, liquidEnabled = true) shouldBe
                Layer2Provider.LIGHTNING
            resolve(sparkEnabled = true, liquidEnabled = true) shouldBe Layer2Provider.SPARK
            resolve(liquidEnabled = true) shouldBe Layer2Provider.LIQUID
        }

        test("global toggles gate their provider") {
            resolve(sparkEnabled = true, sparkGlobalEnabled = false, liquidEnabled = true) shouldBe
                Layer2Provider.LIQUID
            resolve(liquidEnabled = true, liquidGlobalEnabled = false) shouldBe Layer2Provider.NONE
            resolve(lightningEnabled = true, lightningGlobalEnabled = false) shouldBe Layer2Provider.NONE
        }

        test("ineligible Ark no longer masks a usable Spark below it") {
            resolve(arkEnabled = true, arkEligible = false, sparkEnabled = true) shouldBe Layer2Provider.SPARK
            resolve(arkEnabled = true, arkGlobalEnabled = false, lightningEnabled = true) shouldBe
                Layer2Provider.LIGHTNING
        }

        test("seed and watch-only eligibility") {
            resolve(sparkEnabled = true, isBip39Seed = false, liquidEnabled = true) shouldBe Layer2Provider.LIQUID
            resolve(sparkEnabled = true, isWatchOnly = true) shouldBe Layer2Provider.NONE
            resolve(arkEnabled = true, isWatchOnly = true) shouldBe Layer2Provider.NONE
        }

        test("liquid watch-only resolves to Liquid even for watch-only wallets") {
            resolve(liquidWatchOnly = true, isWatchOnly = true) shouldBe Layer2Provider.LIQUID
            resolve(liquidEnabled = true, isWatchOnly = true) shouldBe Layer2Provider.NONE
        }
    }
})
