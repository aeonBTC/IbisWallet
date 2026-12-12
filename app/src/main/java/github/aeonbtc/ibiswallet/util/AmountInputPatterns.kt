package github.aeonbtc.ibiswallet.util

/**
 * Shared amount-input patterns for text fields.
 *
 * Compiled once and reused: the send/receive amount filters run the pattern on
 * every keystroke, so constructing a fresh Regex per call would recompile the
 * pattern each time.
 */
object AmountInputPatterns {
    /** Whole numbers only (sats mode). */
    val INTEGER_REGEX = Regex("^\\d*$")

    /** Up to 2 decimal places (fiat mode). */
    val TWO_DECIMAL_REGEX = Regex("^\\d*\\.?\\d{0,2}$")

    /** Up to 8 decimal places (BTC mode). */
    val EIGHT_DECIMAL_REGEX = Regex("^\\d*\\.?\\d{0,8}$")

    /** Any number of decimal places. */
    val ANY_DECIMAL_REGEX = Regex("^\\d*\\.?\\d*$")
}
