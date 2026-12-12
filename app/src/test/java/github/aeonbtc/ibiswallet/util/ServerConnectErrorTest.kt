package github.aeonbtc.ibiswallet.util

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class ServerConnectErrorTest : FunSpec({

    context("withDetail") {
        test("returns the bare message when no detail is known") {
            ServerConnectError.withDetail(null) shouldBe ServerConnectError.MESSAGE
        }

        test("appends the transport detail") {
            ServerConnectError.withDetail("Connection refused") shouldBe
                "Failed to connect to server: Connection refused"
        }
    }

    context("detailOf") {
        test("extracts the transport detail") {
            ServerConnectError.detailOf(
                "Failed to connect to server: Connection refused",
            ) shouldBe "Connection refused"
        }

        test("returns null for the bare message") {
            ServerConnectError.detailOf(ServerConnectError.MESSAGE) shouldBe null
        }

        test("returns null for an unrelated error") {
            ServerConnectError.detailOf("Server not found") shouldBe null
        }
    }
})
