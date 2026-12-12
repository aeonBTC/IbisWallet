package github.aeonbtc.ibiswallet.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.maps.shouldContainExactly
import io.kotest.matchers.shouldBe

private const val TXID = "83b5a55b21255915dbc0d005230b2c026a004c839edaa716247b96b66490c66a"
private const val BC1_ADDRESS = "bc1qwq25m0tv370ud3s38faf45kc90c8njnjm7myzu"

class Bip329LabelsImportTest : FunSpec({

    context("export and import round trip") {
        test("tx and addr labels survive a round trip") {
            val exported =
                Bip329Labels.export(
                    addressLabels = mapOf(BC1_ADDRESS to "Change"),
                    transactionLabels = mapOf(TXID to "Payment to Alice"),
                )
            val result = Bip329Labels.import(exported)
            result.bitcoinTransactionLabels shouldContainExactly mapOf(TXID to "Payment to Alice")
            result.bitcoinAddressLabels shouldContainExactly mapOf(BC1_ADDRESS to "Change")
        }

        test("blank labels are not exported") {
            val exported =
                Bip329Labels.export(
                    addressLabels = mapOf(BC1_ADDRESS to "   "),
                    transactionLabels = mapOf(TXID to ""),
                )
            exported shouldBe ""
        }

        test("origin is carried on every exported record") {
            val exported =
                Bip329Labels.export(
                    addressLabels = mapOf(BC1_ADDRESS to "Change"),
                    transactionLabels = mapOf(TXID to "Payment"),
                    origin = "wpkh([d34db33f/84'/0'/0'])",
                )
            exported.lines().size shouldBe 2
            exported.lines().forEach { it.contains("wpkh([d34db33f/84'/0'/0'])") shouldBe true }
        }
    }

    context("network routing") {
        test("an explicit network field wins over the default scope") {
            val line =
                """{"type":"tx","ref":"$TXID","label":"Liquid send","network":"liquid"}"""
            val result = Bip329Labels.import(line, Bip329LabelScope.BITCOIN)
            result.liquidTransactionLabels shouldContainExactly mapOf(TXID to "Liquid send")
            result.bitcoinTransactionLabels.size shouldBe 0
        }

        test("records without a network field follow the supplied scope") {
            val line = """{"type":"tx","ref":"$TXID","label":"Spark payment"}"""
            val result = Bip329Labels.import(line, Bip329LabelScope.SPARK)
            result.sparkTransactionLabels shouldContainExactly mapOf(TXID to "Spark payment")
            result.bitcoinTransactionLabels.size shouldBe 0
        }

        test("a later duplicate ref replaces the earlier label") {
            val content = """
                {"type":"tx","ref":"$TXID","label":"First"}
                {"type":"tx","ref":"$TXID","label":"Second"}
            """.trimIndent()
            val result = Bip329Labels.import(content)
            result.bitcoinTransactionLabels shouldContainExactly mapOf(TXID to "Second")
            result.totalLines shouldBe 2
        }
    }

    context("tolerant parsing") {
        test("blank lines are ignored and not counted") {
            val content = "\n\n   \n"
            val result = Bip329Labels.import(content)
            result.totalLines shouldBe 0
            result.errorLines shouldBe 0
        }

        test("a malformed line is counted as an error and skipped") {
            val content = """
                not json at all
                {"type":"tx","ref":"$TXID","label":"Kept"}
            """.trimIndent()
            val result = Bip329Labels.import(content)
            result.errorLines shouldBe 1
            result.bitcoinTransactionLabels shouldContainExactly mapOf(TXID to "Kept")
        }

        test("a mixed import refuses a non-txid transaction ref instead of filing it under Bitcoin") {
            val line = """{"type":"tx","ref":"spark-payment-1","label":"Ambiguous"}"""
            val result = Bip329Labels.import(line, Bip329LabelScope.BOTH)
            result.errorLines shouldBe 1
            result.bitcoinTransactionLabels.size shouldBe 0
            result.sparkTransactionLabels.size shouldBe 0
            result.liquidTransactionLabels.size shouldBe 0
        }

        test("a mixed import still accepts a real txid transaction ref") {
            val line = """{"type":"tx","ref":"$TXID","label":"Fine"}"""
            val result = Bip329Labels.import(line, Bip329LabelScope.BOTH)
            result.errorLines shouldBe 0
            result.bitcoinTransactionLabels shouldContainExactly mapOf(TXID to "Fine")
        }
    }

    context("output spendable flags") {
        test("a valid outpoint is recorded") {
            val line = """{"type":"output","ref":"$TXID:0","spendable":false}"""
            val result = Bip329Labels.import(line)
            result.outputSpendable shouldContainExactly mapOf("$TXID:0" to false)
        }

        test("a non-outpoint ref is rejected without erroring the whole import") {
            val line = """{"type":"output","ref":"not-an-outpoint","spendable":false}"""
            val result = Bip329Labels.import(line)
            result.outputSpendable.size shouldBe 0
        }

        test("a short txid outpoint is rejected") {
            val line = """{"type":"output","ref":"abcd:0","spendable":false}"""
            val result = Bip329Labels.import(line)
            result.outputSpendable.size shouldBe 0
        }
    }
})
