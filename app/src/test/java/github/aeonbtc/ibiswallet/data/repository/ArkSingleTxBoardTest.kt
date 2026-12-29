package github.aeonbtc.ibiswallet.data.repository

import github.aeonbtc.ibiswallet.data.model.ArkTransferState
import github.aeonbtc.ibiswallet.data.model.SignedBoardFunding
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.coroutines.cancellation.CancellationException

class ArkSingleTxBoardTest : FunSpec({

    val funding =
        ArkTransferState.BoardFundingInfo(
            address = "bc1qfunding",
            userPubkey = "02funding",
            expiryHeight = 900_000u,
        )
    val signed =
        SignedBoardFunding(
            signedPsbtBase64 = "cHNidA==",
            txid = "aabbcc",
            feeSats = 200L,
            recipientAmountSats = 50_000L,
        )

    test("mint runs first and build pays the minted address") {
        val order = mutableListOf<String>()
        var builtAddress: String? = null
        val outcome =
            planSingleTxBoard(
                mint = { order += "mint"; funding },
                build = { address -> order += "build"; builtAddress = address; signed },
                register = { _, _ -> order += "register"; Result.success(signed.txid) },
            )
        outcome.shouldBeInstanceOf<SingleTxBoardOutcome.Registered>()
        order shouldBe listOf("mint", "build", "register")
        builtAddress shouldBe funding.address
    }

    test("null mint falls back without building or registering") {
        var built = false
        var registered = false
        val outcome =
            planSingleTxBoard(
                mint = { null },
                build = { built = true; signed },
                register = { _, _ -> registered = true; Result.success(signed.txid) },
            )
        outcome.shouldBeInstanceOf<SingleTxBoardOutcome.Fallback>()
        built shouldBe false
        registered shouldBe false
    }

    test("mint failure falls back without building and keeps the cause") {
        val boom = IllegalStateException("server unreachable")
        var built = false
        val outcome =
            planSingleTxBoard(
                mint = { throw boom },
                build = { built = true; signed },
                register = { _, _ -> Result.success(signed.txid) },
            )
        (outcome as SingleTxBoardOutcome.Fallback).cause shouldBe boom
        built shouldBe false
    }

    test("matching txid registers the signed funding") {
        val outcome =
            planSingleTxBoard(
                mint = { funding },
                build = { signed },
                register = { _, _ -> Result.success("AABBCC") },
            )
        (outcome as SingleTxBoardOutcome.Registered).signed shouldBe signed
    }

    test("register receives the exact signed psbt and minted funding info") {
        var seenPsbt: String? = null
        var seenFunding: ArkTransferState.BoardFundingInfo? = null
        planSingleTxBoard(
            mint = { funding },
            build = { signed },
            register = { psbt, info ->
                seenPsbt = psbt
                seenFunding = info
                Result.success(signed.txid)
            },
        )
        seenPsbt shouldBe signed.signedPsbtBase64
        seenFunding shouldBe funding
    }

    test("build failure falls back and keeps the cause") {
        val boom = IllegalStateException("insufficient funds")
        val outcome =
            planSingleTxBoard(
                mint = { funding },
                build = { throw boom },
                register = { _, _ -> Result.success(signed.txid) },
            )
        (outcome as SingleTxBoardOutcome.Fallback).cause shouldBe boom
    }

    test("build failure never calls register") {
        var registered = false
        planSingleTxBoard(
            mint = { funding },
            build = { throw IllegalStateException("x") },
            register = { _, _ -> registered = true; Result.success(signed.txid) },
        )
        registered shouldBe false
    }

    test("bark rejection falls back and keeps the cause") {
        val outcome =
            planSingleTxBoard(
                mint = { funding },
                build = { signed },
                register = { _, _ -> Result.failure(IllegalStateException("expired")) },
            )
        (outcome as SingleTxBoardOutcome.Fallback).cause?.message shouldBe "expired"
    }

    test("txid mismatch fails closed instead of falling back") {
        val outcome =
            planSingleTxBoard(
                mint = { funding },
                build = { signed },
                register = { _, _ -> Result.success("ffff") },
            )
        outcome shouldBe SingleTxBoardOutcome.TxidMismatch
    }

    test("cancellation during mint is rethrown") {
        shouldThrow<CancellationException> {
            planSingleTxBoard(
                mint = { throw CancellationException("cancelled") },
                build = { signed },
                register = { _, _ -> Result.success(signed.txid) },
            )
        }
    }

    test("cancellation during build is rethrown") {
        shouldThrow<CancellationException> {
            planSingleTxBoard(
                mint = { funding },
                build = { throw CancellationException("cancelled") },
                register = { _, _ -> Result.success(signed.txid) },
            )
        }
    }

    test("cancellation during register is rethrown, not turned into a fallback") {
        shouldThrow<CancellationException> {
            planSingleTxBoard(
                mint = { funding },
                build = { signed },
                register = { _, _ -> throw CancellationException("cancelled") },
            )
        }
    }
})
