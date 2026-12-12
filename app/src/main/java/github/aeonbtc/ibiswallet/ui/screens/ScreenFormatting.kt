package github.aeonbtc.ibiswallet.ui.screens

import github.aeonbtc.ibiswallet.data.local.SecureStorage
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Currency
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
