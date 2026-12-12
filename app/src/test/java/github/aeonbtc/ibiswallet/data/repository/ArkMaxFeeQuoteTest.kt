package github.aeonbtc.ibiswallet.data.repository

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException

class ArkMaxFeeQuoteTest : FunSpec({
    data class TestEstimate(val grossSats: Long)

    test("max quote finds the exact affordable recipient amount") {
        val result =
            findArkMaxFeeQuote(
                maxBudget = 10_000L,
                grossAmountSats = TestEstimate::grossSats,
                estimate = { amount -> TestEstimate(amount + 125L) },
            )

        result?.amountSats shouldBe 9_875L
    }

    test("max quote retains the estimate from the selected probe") {
        val probes = mutableListOf<Long>()
        val result =
            findArkMaxFeeQuote(
                maxBudget = 10_000L,
                grossAmountSats = TestEstimate::grossSats,
                estimate = { amount ->
                    probes += amount
                    TestEstimate(amount + 125L)
                },
            )

        probes.count { it == result?.amountSats } shouldBe 1
    }

    test("a failed estimate is treated as unaffordable without losing a lower quote") {
        val result =
            findArkMaxFeeQuote(
                maxBudget = 100L,
                grossAmountSats = TestEstimate::grossSats,
                estimate = { amount ->
                    if (amount > 80L) error("too large")
                    TestEstimate(amount + 10L)
                },
            )

        result?.amountSats shouldBe 80L
    }

    test("max quote does not swallow preview cancellation") {
        shouldThrow<CancellationException> {
            findArkMaxFeeQuote(
                maxBudget = 100L,
                grossAmountSats = TestEstimate::grossSats,
                estimate = { _ -> throw CancellationException("preview timeout") },
            )
        }
    }
})
