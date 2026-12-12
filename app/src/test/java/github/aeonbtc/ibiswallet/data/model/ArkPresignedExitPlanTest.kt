package github.aeonbtc.ibiswallet.data.model

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ArkPresignedExitPlanTest : FunSpec({

    fun plan(
        vtxoIds: List<String> = listOf("aa"),
        chainTipHeight: Int? = 800_000,
        generatedAtMs: Long = 1_700_000_000_000L,
        exits: List<ArkPresignedExit> = emptyList(),
        waves: List<ArkPresignedWave> = emptyList(),
    ) = ArkPresignedExitPlan(
        vtxoIds = vtxoIds,
        chainTipHeight = chainTipHeight,
        feeRateSatPerVb = 2L,
        generatedAtMs = generatedAtMs,
        exits = exits,
        waves = waves,
    )

    fun package_(vtxoId: String = "aa") =
        ArkPresignedExitPackage(
            vtxoId = vtxoId,
            exit = ArkExitTransaction(txid = "exit-$vtxoId", txHex = "00"),
            childTxid = "child-$vtxoId",
            childTxHex = "01",
            packageFeeSats = 1_234L,
        )

    test("counts packages and fully signed exits") {
        val plan =
            plan(
                exits =
                    listOf(
                        ArkPresignedExit("aa", ArkPresignedExitStatus.FULLY_SIGNED, totalFeeSats = 1_234L),
                        ArkPresignedExit("bb", ArkPresignedExitStatus.PARTIALLY_SIGNED, lastWave = 0),
                    ),
                waves = listOf(ArkPresignedWave(index = 0, packages = listOf(package_()))),
            )
        plan.packageCount shouldBe 1
        plan.fullySignedCount shouldBe 1
    }

    test("a plan with no packages and no mempool work is not broadcastable") {
        plan(exits = listOf(ArkPresignedExit("aa", ArkPresignedExitStatus.UNSIGNED)))
            .hasBroadcastableWork shouldBe false
    }

    test("a mempool-only wave is broadcastable") {
        plan(
            waves =
                listOf(
                    ArkPresignedWave(
                        index = 0,
                        packages = emptyList(),
                        inMempool = listOf(ArkExitTransaction("exit-aa", "00")),
                    ),
                ),
        ).hasBroadcastableWork shouldBe true
    }

    test("plan matches the wallet when the tip and every signed txo are live") {
        plan().isStale(chainTipHeight = 800_000, liveVtxoIds = setOf("aa")) shouldBe false
    }

    test("plan is stale once the chain moves") {
        plan().isStale(chainTipHeight = 800_001, liveVtxoIds = setOf("aa")) shouldBe true
    }

    test("plan is stale when a signed txo left the wallet's live set") {
        plan().isStale(chainTipHeight = 800_000, liveVtxoIds = setOf("bb")) shouldBe true
    }

    test("unknown heights never mark a plan stale") {
        plan(chainTipHeight = null).isStale(chainTipHeight = null, liveVtxoIds = setOf("aa")) shouldBe false
    }
})
