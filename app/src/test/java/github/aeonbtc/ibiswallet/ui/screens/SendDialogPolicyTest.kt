package github.aeonbtc.ibiswallet.ui.screens

import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.ArkSendState
import github.aeonbtc.ibiswallet.data.model.SparkSendState
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private fun arkPreview() =
    ArkSendState.Preview(
        destination = "ark1pexample",
        amountSats = 1_000L,
        feeSats = 10L,
        method = "arkoor",
    )

private fun sparkPreview() =
    SparkSendState.Preview(
        paymentRequest = "lnbc1example",
        amountSats = 1_000L,
        feeSats = 10L,
        method = "lightning",
    )

class SendDialogPolicyTest : FunSpec({

    context("Ark title") {
        test("sending shows the in-progress title") {
            SendDialogPolicy.arkTitleRes(ArkSendState.Sending) shouldBe
                R.string.ark_send_status_title
        }

        test("multi sending shows the in-progress title") {
            SendDialogPolicy.arkTitleRes(ArkSendState.MultiSending(completed = 1, total = 3)) shouldBe
                R.string.ark_send_status_title
        }

        test("sent shows the sent title") {
            SendDialogPolicy.arkTitleRes(ArkSendState.Sent()) shouldBe
                R.string.ark_send_status_sent_title
        }

        test("multi sent shows the sent title even when some payments failed") {
            SendDialogPolicy.arkTitleRes(ArkSendState.MultiSent(succeeded = 1, failed = 2)) shouldBe
                R.string.ark_send_status_sent_title
        }

        test("error shows the failure title") {
            SendDialogPolicy.arkTitleRes(ArkSendState.Error("boom")) shouldBe
                R.string.ark_send_status_failed_title
        }

        test("preview uses the neutral title while work is still pending") {
            SendDialogPolicy.arkTitleRes(arkPreview()) shouldBe R.string.loc_81f5c0cf
        }

        test("idle uses the neutral title") {
            SendDialogPolicy.arkTitleRes(ArkSendState.Idle) shouldBe R.string.loc_81f5c0cf
        }
    }

    context("Spark title") {
        test("sending shows the in-progress title") {
            SendDialogPolicy.sparkTitleRes(SparkSendState.Sending) shouldBe
                R.string.spark_send_status_title
        }

        test("sent shows the sent title") {
            SendDialogPolicy.sparkTitleRes(SparkSendState.Sent(null)) shouldBe
                R.string.spark_send_status_sent_title
        }

        test("multi sent shows the sent title") {
            SendDialogPolicy.sparkTitleRes(SparkSendState.MultiSent(succeeded = 2, failed = 1)) shouldBe
                R.string.spark_send_status_sent_title
        }

        test("error shows the failure title") {
            SendDialogPolicy.sparkTitleRes(SparkSendState.Error("boom")) shouldBe
                R.string.spark_send_status_failed_title
        }

        test("preview uses the neutral title") {
            SendDialogPolicy.sparkTitleRes(sparkPreview()) shouldBe R.string.loc_81f5c0cf
        }

        test("Ark and Spark titles differ for the same phase") {
            SendDialogPolicy.arkTitleRes(ArkSendState.Sending) shouldNotBe
                SendDialogPolicy.sparkTitleRes(SparkSendState.Sending)
        }
    }

    context("Ark retry remainder") {
        test("offered when a multi-send left payments unsent") {
            SendDialogPolicy.arkShowsRetryRemainder(ArkSendState.MultiSent(succeeded = 1, failed = 2)) shouldBe
                true
        }

        test("not offered when every payment succeeded") {
            SendDialogPolicy.arkShowsRetryRemainder(ArkSendState.MultiSent(succeeded = 3, failed = 0)) shouldBe
                false
        }

        test("not offered outside a multi-send") {
            SendDialogPolicy.arkShowsRetryRemainder(ArkSendState.Error("boom")) shouldBe false
            SendDialogPolicy.arkShowsRetryRemainder(ArkSendState.Sent()) shouldBe false
            SendDialogPolicy.arkShowsRetryRemainder(arkPreview()) shouldBe false
        }
    }

    context("completion") {
        test("Ark treats a single send as done") {
            SendDialogPolicy.arkCompletion(ArkSendState.Sent()) shouldBe SendDialogCompletion.Done
        }

        test("Ark only treats a multi-send as done when nothing failed") {
            SendDialogPolicy.arkCompletion(ArkSendState.MultiSent(succeeded = 3, failed = 0)) shouldBe
                SendDialogCompletion.Done
        }

        test("Ark leaves a partially-failed multi-send dismissible, not done") {
            SendDialogPolicy.arkCompletion(ArkSendState.MultiSent(succeeded = 1, failed = 2)) shouldBe
                SendDialogCompletion.Dismiss
        }

        test("Ark is not done while sending or after a failure") {
            SendDialogPolicy.arkCompletion(ArkSendState.Sending) shouldBe SendDialogCompletion.Dismiss
            SendDialogPolicy.arkCompletion(ArkSendState.Error("boom")) shouldBe
                SendDialogCompletion.Dismiss
            SendDialogPolicy.arkCompletion(ArkSendState.Idle) shouldBe SendDialogCompletion.Dismiss
        }

        test("Spark treats any finished multi-send as done") {
            SendDialogPolicy.sparkCompletion(SparkSendState.Sent(null)) shouldBe
                SendDialogCompletion.Done
            SendDialogPolicy.sparkCompletion(SparkSendState.MultiSent(succeeded = 2, failed = 1)) shouldBe
                SendDialogCompletion.Done
        }

        test("Spark is not done while sending or after a failure") {
            SendDialogPolicy.sparkCompletion(SparkSendState.Sending) shouldBe
                SendDialogCompletion.Dismiss
            SendDialogPolicy.sparkCompletion(SparkSendState.Error("boom")) shouldBe
                SendDialogCompletion.Dismiss
        }

        test("the rails disagree on a partially-failed multi-send by design") {
            SendDialogPolicy.arkCompletion(ArkSendState.MultiSent(succeeded = 1, failed = 2)) shouldBe
                SendDialogCompletion.Dismiss
            SendDialogPolicy.sparkCompletion(SparkSendState.MultiSent(succeeded = 1, failed = 2)) shouldBe
                SendDialogCompletion.Done
        }
    }
})
