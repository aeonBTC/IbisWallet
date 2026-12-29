package github.aeonbtc.ibiswallet.util

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Finds the largest exact recipient amount that still fits within the wallet's
 * spendable budget once fees are paid on top.
 *
 * [lowerBoundSats] lets callers that already verified a feasible amount
 * (for example an analytically derived drain amount) search only the
 * remaining range above it instead of the full balance range. Callers must
 * only pass a lower bound they have verified with [canSendAmount]; the
 * predicate is otherwise assumed monotonic (feasible amounts stay feasible
 * when reduced), as before.
 */
suspend fun findMaxExactSendAmount(
    upperBoundSats: Long,
    lowerBoundSats: Long = 1L,
    canSendAmount: suspend (Long) -> Boolean,
): Long {
    if (upperBoundSats <= 0L) return 0L

    var low = lowerBoundSats.coerceAtLeast(1L)
    if (low > upperBoundSats) return 0L
    var high = upperBoundSats
    var best = 0L

    while (low <= high) {
        // Each probe builds and signs a full PSBT. Cancelling a superseded
        // max-send estimate must stop the loop promptly instead of running
        // dozens of extra probes on a IO thread.
        currentCoroutineContext().ensureActive()
        val mid = low + ((high - low) / 2)
        if (canSendAmount(mid)) {
            best = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }

    return best
}

/**
 * Finds the smallest funding amount whose net delivered amount meets the target.
 *
 * Useful for provider flows where service or payout fees are deducted from the
 * funded amount, but the app must still enforce a minimum delivered amount.
 */
fun findMinimumFundingAmount(
    targetNetAmountSats: Long,
    startingFundingAmountSats: Long,
    maxFundingAmountSats: Long = 0L,
    netAmountAtFunding: (Long) -> Long,
): Long {
    if (targetNetAmountSats <= 0L) return 0L

    val start = maxOf(1L, startingFundingAmountSats)
    if (netAmountAtFunding(start) >= targetNetAmountSats) {
        return start
    }

    val hardMax = if (maxFundingAmountSats > 0L) maxFundingAmountSats else Long.MAX_VALUE
    var low = start + 1L
    var high = start

    while (high < hardMax && netAmountAtFunding(high) < targetNetAmountSats) {
        high =
            if (high > hardMax / 2L) {
                hardMax
            } else {
                (high * 2L).coerceAtMost(hardMax)
            }
    }

    if (netAmountAtFunding(high) < targetNetAmountSats) {
        return high
    }

    var best = high
    while (low <= high) {
        val mid = low + ((high - low) / 2L)
        if (netAmountAtFunding(mid) >= targetNetAmountSats) {
            best = mid
            high = mid - 1L
        } else {
            low = mid + 1L
        }
    }

    return best
}
