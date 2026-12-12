package github.aeonbtc.ibiswallet.data.repository

import kotlinx.coroutines.CancellationException

/** Largest affordable recipient amount and the quote already obtained for that amount. */
internal data class ArkMaxFeeQuote<T>(
    val amountSats: Long,
    val estimate: T,
)

/**
 * Binary-search the largest amount whose quoted gross value fits [maxBudget].
 * Retaining the estimate avoids a final network/native query for the selected amount.
 */
internal suspend fun <T> findArkMaxFeeQuote(
    maxBudget: Long,
    grossAmountSats: (T) -> Long,
    estimate: suspend (Long) -> T,
): ArkMaxFeeQuote<T>? {
    if (maxBudget <= 0L) return null
    var lo = 1L
    var hi = maxBudget
    var best: ArkMaxFeeQuote<T>? = null
    var guard = 0
    while (lo <= hi && guard < 40) {
        guard++
        val mid = lo + (hi - lo) / 2L
        val quote =
            try {
                estimate(mid)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        val gross = quote?.let(grossAmountSats) ?: Long.MAX_VALUE
        if (quote != null && gross <= maxBudget) {
            best = ArkMaxFeeQuote(mid, quote)
            lo = mid + 1L
        } else {
            hi = mid - 1L
        }
    }
    return best
}
