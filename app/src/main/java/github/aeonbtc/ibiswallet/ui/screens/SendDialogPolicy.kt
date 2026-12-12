package github.aeonbtc.ibiswallet.ui.screens

import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.ArkSendState
import github.aeonbtc.ibiswallet.data.model.SparkSendState

/** What closing the send-status dialog should do once a transfer has finished. */
enum class SendDialogCompletion {
    /** The transfer completed, so closing should clear the send draft and leave the screen. */
    Done,

    /** Not finished, or failed, so closing only hides the dialog. */
    Dismiss,
}

/**
 * The state-to-UI decisions used by the send-status dialogs, kept free of Compose so the
 * mappings can be unit tested.
 *
 * Ark and Spark disagree on purpose in one place: a multi-send leaves the dialog in the
 * "done" state only when every payment succeeded (Ark), while Spark treats any finished
 * multi-send as done. Both titles are otherwise the same three-way split.
 */
object SendDialogPolicy {
    fun arkTitleRes(state: ArkSendState): Int =
        when (state) {
            ArkSendState.Sending,
            is ArkSendState.MultiSending,
            -> R.string.ark_send_status_title
            is ArkSendState.Sent,
            is ArkSendState.MultiSent,
            -> R.string.ark_send_status_sent_title
            is ArkSendState.Error -> R.string.ark_send_status_failed_title
            else -> R.string.loc_81f5c0cf
        }

    fun sparkTitleRes(state: SparkSendState): Int =
        when (state) {
            SparkSendState.Sending,
            is SparkSendState.MultiSending,
            -> R.string.spark_send_status_title
            is SparkSendState.Sent,
            is SparkSendState.MultiSent,
            -> R.string.spark_send_status_sent_title
            is SparkSendState.Error -> R.string.spark_send_status_failed_title
            else -> R.string.loc_81f5c0cf
        }

    /** Ark offers a retry action only when a multi-send left some payments unsent. */
    fun arkShowsRetryRemainder(state: ArkSendState): Boolean =
        state is ArkSendState.MultiSent && state.failed > 0

    fun arkCompletion(state: ArkSendState): SendDialogCompletion =
        if (state is ArkSendState.Sent ||
            (state is ArkSendState.MultiSent && state.failed == 0)
        ) {
            SendDialogCompletion.Done
        } else {
            SendDialogCompletion.Dismiss
        }

    fun sparkCompletion(state: SparkSendState): SendDialogCompletion =
        if (state is SparkSendState.Sent || state is SparkSendState.MultiSent) {
            SendDialogCompletion.Done
        } else {
            SendDialogCompletion.Dismiss
        }
}
