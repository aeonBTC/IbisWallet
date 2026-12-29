package github.aeonbtc.ibiswallet.data.repository

import github.aeonbtc.ibiswallet.data.model.ArkTransferState
import github.aeonbtc.ibiswallet.data.model.SignedBoardFunding
import kotlin.coroutines.cancellation.CancellationException

/** Result of the build + register phases of a single-tx Ark self-board. */
sealed interface SingleTxBoardOutcome {
    /** Bark committed to [signed]; broadcast exactly that tx next. No fallback past this point. */
    data class Registered(val signed: SignedBoardFunding) : SingleTxBoardOutcome

    /**
     * Nothing was registered with Bark - use the legacy fund-then-board path.
     * [cause] is the mint/build/register error to surface if no fallback is available.
     */
    data class Fallback(val cause: Throwable?) : SingleTxBoardOutcome

    /**
     * Bark registered a board for a different txid than the one we signed.
     * Fail closed - neither broadcast nor fall back to a second funding tx.
     */
    data object TxidMismatch : SingleTxBoardOutcome
}

/**
 * Mint a fresh board funding address at confirm time, build + sign the L1 funding
 * tx against it, and register that exact signed tx with Bark (`boardPsbt`).
 *
 * The mint runs inside this flow on purpose: the server keeps a board cosign
 * session only briefly and signs one exit transaction per session, so the
 * address must be minted immediately before `boardPsbt` - a preview-time mint
 * can be stale by confirm, and a changed funding transaction needs a new address.
 * [mint] returning null (no live Bark session/mint failure) is a clean fallback
 * with nothing built or registered.
 *
 * Ordering matters - Bark must commit to the exact signed txid before anything is
 * broadcast. Cancellation is always rethrown (never turned into a fallback) - a
 * cancelled register call may still have succeeded server-side, and falling back
 * would broadcast a second, different funding tx.
 */
suspend fun planSingleTxBoard(
    mint: suspend () -> ArkTransferState.BoardFundingInfo?,
    build: suspend (recipientAddress: String) -> SignedBoardFunding,
    register: suspend (signedPsbtBase64: String, funding: ArkTransferState.BoardFundingInfo) -> Result<String>,
): SingleTxBoardOutcome {
    val funding =
        try {
            mint()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return SingleTxBoardOutcome.Fallback(e)
        } ?: return SingleTxBoardOutcome.Fallback(null)
    val signed =
        try {
            build(funding.address)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return SingleTxBoardOutcome.Fallback(e)
        }
    val boardTxid =
        try {
            register(signed.signedPsbtBase64, funding).getOrThrow()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return SingleTxBoardOutcome.Fallback(e)
        }
    return if (boardTxid.equals(signed.txid, ignoreCase = true)) {
        SingleTxBoardOutcome.Registered(signed)
    } else {
        SingleTxBoardOutcome.TxidMismatch
    }
}
