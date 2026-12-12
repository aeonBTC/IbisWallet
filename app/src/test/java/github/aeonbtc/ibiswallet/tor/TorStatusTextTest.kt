package github.aeonbtc.ibiswallet.tor

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class TorStatusTextTest : FunSpec({

    test("bootstrap label carries the reported percentage") {
        formatTorBootstrappingLabel("Bootstrapping", 42) shouldBe "Bootstrapping 42%"
    }

    test("bootstrap label is unchanged while progress is unknown") {
        formatTorBootstrappingLabel("Bootstrapping", null) shouldBe "Bootstrapping"
    }

    test("bootstrap progress is parsed from a control-port phase reply") {
        parseTorBootstrapProgress(
            "NOTICE BOOTSTRAP PROGRESS=42 TAG=conn_done SUMMARY=\"Done\"",
        ) shouldBe 42
    }

    test("bootstrap progress is null when the reply has no percentage") {
        parseTorBootstrapProgress("NOTICE BOOTSTRAP TAG=done SUMMARY=\"Done\"") shouldBe null
    }
})
