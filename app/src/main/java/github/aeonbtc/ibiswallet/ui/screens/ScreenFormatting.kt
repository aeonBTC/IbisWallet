package github.aeonbtc.ibiswallet.ui.screens

import github.aeonbtc.ibiswallet.data.local.SecureStorage
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Currency
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToLong

private const val SATS_PER_BTC = 100_000_000.0

private val satsNumberFormat = ThreadLocal.withInitial { NumberFormat.getNumberInstance(Locale.US) }

private val currencyNumberFormats =
    ThreadLocal.withInitial { HashMap<Pair<String, Locale>, NumberFormat>() }

private val dateFormats =
    ThreadLocal.withInitial { HashMap<Triple<String, Locale, String>, SimpleDateFormat>() }

private fun currencyFormat(currencyCode: String, locale: Locale): NumberFormat =
    currencyNumberFormats.get()!!.getOrPut(currencyCode to locale) {
        NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance(currencyCode)
        }
    }

private fun dateFormat(
    pattern: String,
    locale: Locale,
    timeZoneId: String,
): SimpleDateFormat =
    dateFormats.get()!!.getOrPut(Triple(pattern, locale, timeZoneId)) {
        SimpleDateFormat(pattern, locale).apply { timeZone = TimeZone.getTimeZone(timeZoneId) }
    }

fun formatBtc(sats: ULong): String {
    val btc = sats.toDouble() / SATS_PER_BTC
    return String.format(Locale.US, "%.8f", btc)
}

fun formatSats(sats: ULong): String = satsNumberFormat.get()!!.format(sats.toLong())

/**
 * Formats a balance or tx amount. When [includeUnit] is true and [useSats], appends lowercase **sats**
 * after the number (never **Sats**: that casing is reserved for standalone denomination labels).
 */
fun formatAmount(
    sats: ULong,
    useSats: Boolean,
    includeUnit: Boolean = false,
): String {
    val amount = if (useSats) formatSats(sats) else formatBtc(sats)
    if (!includeUnit) return amount
    return if (useSats) "$amount sats" else "$amount BTC"
}

fun formatFiat(
    amount: Double,
    currencyCode: String,
): String {
    val normalizedCode = currencyCode.uppercase(Locale.US)
    return try {
        // USD - use US locale so the symbol is "$", not "US$" (default locale disambiguates $ currencies).
        val formatLocale = if (normalizedCode == "USD") Locale.US else Locale.getDefault()
        currencyFormat(normalizedCode, formatLocale).format(amount)
    } catch (_: IllegalArgumentException) {
        val fallback =
            NumberFormat.getNumberInstance(Locale.US).apply {
                minimumFractionDigits = 2
                maximumFractionDigits = 2
            }
        "$normalizedCode ${fallback.format(amount)}"
    }
}

fun formatUsd(amount: Double): String = formatFiat(amount, "USD")

/**
 * Parse a BTC-denominated text field directly to sats with BigDecimal. The
 * legacy Double path rounded near the 0.5-sat boundary, which could move a
 * payment by ±1 sat for some decimal inputs.
 */
internal fun parseBtcInputToSats(raw: String): Long? {
    val text = raw.trim().replace(",", "")
    if (text.isEmpty() || text.length > 20) return null
    val btc = text.toBigDecimalOrNull() ?: return null
    if (btc <= BigDecimal.ZERO || btc > BigDecimal("21000000")) return null
    return runCatching {
        btc.setScale(8, RoundingMode.HALF_UP)
            .movePointRight(8)
            .longValueExact()
    }.getOrNull()
}

/** Result of one step of the BTC -> Sats -> USD amount-mode cycle. */
internal data class AmountModeCycle(
    val input: String,
    val isUsdMode: Boolean,
    val flipDenomination: Boolean,
)

/**
 * Next step of the BTC -> Sats -> USD -> BTC cycle for an amount field: the
 * converted input text, the new USD-mode flag, and whether the persisted
 * BTC/sats denomination must flip so the target unit matches. The USD step
 * is skipped when no usable price is available (fiat off), leaving a plain
 * BTC <-> Sats cycle; a field already in USD mode then exits to BTC with
 * its input cleared. Returns null when a
 * non-empty input cannot be parsed in the current mode - the caller then
 * leaves the mode untouched rather than misreading the number.
 */
internal fun cycleAmountModeInput(
    amountInput: String,
    isUsdMode: Boolean,
    useSats: Boolean,
    btcPrice: Double?,
): AmountModeCycle? {
    val price = btcPrice?.takeIf { it > 0 }
    val targetUsd: Boolean
    val targetSats: Boolean
    val flipDenomination: Boolean
    when {
        isUsdMode -> {
            targetUsd = false
            targetSats = false
            flipDenomination = useSats
        }
        useSats && price != null -> {
            targetUsd = true
            targetSats = useSats
            flipDenomination = false
        }
        useSats -> {
            targetUsd = false
            targetSats = false
            flipDenomination = true
        }
        else -> {
            targetUsd = false
            targetSats = true
            flipDenomination = true
        }
    }
    if (amountInput.isBlank()) {
        return AmountModeCycle(amountInput, targetUsd, flipDenomination)
    }
    val sats =
        when {
            isUsdMode -> {
                val usd = amountInput.replace(",", "").toDoubleOrNull() ?: return null
                // Price vanished while in USD mode (source turned off): exit to
                // BTC with the input cleared rather than misreading USD text.
                val usablePrice =
                    price ?: return AmountModeCycle("", targetUsd, flipDenomination)
                (usd / usablePrice * 100_000_000.0).roundToLong()
            }

            useSats -> amountInput.replace(",", "").toLongOrNull() ?: return null
            else -> parseBtcInputToSats(amountInput) ?: return null
        }
    val text =
        when {
            targetUsd -> {
                val usablePrice = price ?: return null
                String.format(Locale.US, "%.2f", (sats / 100_000_000.0) * usablePrice)
            }

            targetSats -> sats.toString()
            else ->
                String.format(Locale.US, "%.8f", sats / 100_000_000.0)
                    .trimEnd('0')
                    .trimEnd('.')
        }
    return AmountModeCycle(text, targetUsd, flipDenomination)
}

enum class BalanceDateFormat(
    val storageValue: String,
    val datePattern: String,
) {
    MONTH_DD_YYYY(SecureStorage.DATE_FORMAT_MONTH_DD_YYYY, "MMMM d, yyyy"),
    MM_DD_YY(SecureStorage.DATE_FORMAT_MM_DD_YY, "MM/dd/yy"),
    DD_MM_YY(SecureStorage.DATE_FORMAT_DD_MM_YY, "dd/MM/yy"),
    YYYY_MM_DD(SecureStorage.DATE_FORMAT_YYYY_MM_DD, "yyyy/MM/dd"),
    ;

    companion object {
        fun fromStorageValue(value: String?): BalanceDateFormat =
            entries.find { it.storageValue == value } ?: MM_DD_YY
    }
}

fun formatBalanceTimestamp(
    timestamp: Long,
    dateFormatStorageValue: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
): String {
    if (timestamp <= 0L) return ""
    return formatTimestamp(
        timestampMillis = normalizeTimestampMillis(timestamp),
        dateFormatStorageValue = dateFormatStorageValue,
        separator = " · ",
    )
}

/** Date only (no time), using the user's balance date-format setting. */
fun formatBalanceDate(
    timestamp: Long,
    dateFormatStorageValue: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
): String {
    if (timestamp <= 0L) return ""
    val date = Date(normalizeTimestampMillis(timestamp))
    val balanceDateFormat = BalanceDateFormat.fromStorageValue(dateFormatStorageValue)
    return dateFormat(balanceDateFormat.datePattern, Locale.getDefault(), TimeZone.getDefault().id).format(date)
}

fun formatFullTimestamp(
    timestamp: Long,
    dateFormatStorageValue: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
): String {
    if (timestamp <= 0L) return ""
    return formatTimestamp(
        timestampMillis = normalizeTimestampMillis(timestamp),
        dateFormatStorageValue = dateFormatStorageValue,
        separator = " ",
    )
}

private fun formatTimestamp(
    timestampMillis: Long,
    dateFormatStorageValue: String,
    separator: String,
): String {
    val date = Date(timestampMillis)
    val locale = Locale.getDefault()
    val balanceDateFormat = BalanceDateFormat.fromStorageValue(dateFormatStorageValue)
    val timeZoneId = TimeZone.getDefault().id
    val dateText = dateFormat(balanceDateFormat.datePattern, locale, timeZoneId).format(date)
    val timeText = dateFormat("HH:mm", locale, timeZoneId).format(date)
    return "$dateText$separator$timeText"
}

private fun normalizeTimestampMillis(timestamp: Long): Long {
    return if (timestamp > 10_000_000_000L) timestamp else timestamp * 1000L
}

fun formatVBytes(vBytes: Double): String {
    val formatted = String.format(Locale.US, "%.2f", vBytes)
    return formatted.trimEnd('0').trimEnd('.')
}

/**
 * Recipient preview for send verification - first and last 12 characters of the
 * address, separated by an ellipsis.
 */
fun formatTruncatedAddress(address: String?): String {
    if (address.isNullOrBlank()) return ""
    val trimmed = address.trim()
    return "${trimmed.take(12)}...${trimmed.takeLast(12)}"
}

/**
 * Display formatting for addresses/invoices - groups of 7 chars.
 * Short (SegWit) → 2 lines; Taproot → 3 lines.
 * Silent Payment (`sp1`) → 2 chunked lines with a middle ellipsis.
 * Long (Liquid confidential / invoices) → single-line head...tail.
 */
fun formatChunkedAddress(address: String?): String {
    if (address.isNullOrBlank()) return ""
    val isSilentPayment =
        address.startsWith("sp1", ignoreCase = true) ||
            address.startsWith("tsp1", ignoreCase = true)
    if (isSilentPayment) {
        val chunks = address.chunked(7)
        val perLine = 3
        if (chunks.size <= perLine * 2) {
            return chunks
                .chunked(perLine)
                .joinToString("\n") { it.joinToString(" ") }
        }
        val head = chunks.take(perLine).joinToString(" ")
        val tailRaw = chunks.takeLast(perLine)
        val last = tailRaw.last()
        val prefix =
            if (last.length >= 4) {
                last.take(4)
            } else {
                (tailRaw.getOrNull(tailRaw.lastIndex - 1).orEmpty() + last).takeLast(4)
            }
        val tail = (tailRaw.dropLast(1) + "$prefix...").joinToString(" ")
        return "$head\n$tail"
    }
    // Confidential Liquid (~90+) and long APIs overwhelm the popup; one-line edges only.
    if (address.length > 62) {
        val edge = 12
        return "${address.take(edge)}...${address.takeLast(edge)}"
    }
    val chunks = address.chunked(7)
    val numLines = if (address.length > 50) 3 else 2
    val perLine = (chunks.size + numLines - 1) / numLines
    return chunks
        .chunked(perLine)
        .joinToString("\n") { it.joinToString(" ") }
}
