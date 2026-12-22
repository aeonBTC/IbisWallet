package github.aeonbtc.ibiswallet.data.payjoin

import github.aeonbtc.ibiswallet.util.BitcoinUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.URLDecoder
import java.util.Locale

object PayjoinDefaults {
    val DEFAULT_DIRECTORIES: List<String> =
        listOf(
            "https://pj.bobspacebkk.com",
            "https://pj.pow.plan-b.foundation",
            "https://payjoin.lab.vinteum.org",
            "https://payjoin.achow101.com",
            "https://pj.bullbitcoin.com",
        )

    val DEFAULT_OHTTP_RELAYS: List<String> =
        listOf(
            "https://pj.benalleng.com",
            "https://pj.bobspacebkk.com",
            "https://pj.pow.plan-b.foundation",
            "https://payjoin.lab.vinteum.org",
            "https://payjoin.achow101.com",
            "https://pj.bullbitcoin.com",
        )

    const val DEFAULT_RECEIVER_EXPIRATION_SECS: ULong = 1800UL
    const val DEFAULT_RECEIVER_MAX_FEE_RATE_SAT_PER_VB: ULong = 25UL
    const val POLL_INTERVAL_MS: Long = 4_000L
    const val TRANSIENT_RETRY_DELAY_MS: Long = 5_000L
    const val MAX_OHTTP_KEYS_BODY_BYTES: Int = 65_602
    const val MAX_OHTTP_RESPONSE_BYTES: Int = 65_536
}

enum class PayjoinRole {
    SENDER,
    RECEIVER,
}

enum class PayjoinSessionStatus {
    INITIALIZING,
    POSTING_ORIGINAL,
    WAITING_FOR_PROPOSAL,
    PROPOSAL_READY_FOR_AUTH,
    SIGNING_PROPOSAL,
    WAITING_FOR_ORIGINAL,
    PROCESSING_ORIGINAL,
    PROPOSAL_SENT,
    COMPLETED_PAYJOIN,
    COMPLETED_FALLBACK,
    EXPIRED,
    FAILED,
    CANCELLED,
    ;

    val isTerminal: Boolean
        get() =
            this == COMPLETED_PAYJOIN ||
                this == COMPLETED_FALLBACK ||
                this == EXPIRED ||
                this == FAILED ||
                this == CANCELLED

    val isActivePollable: Boolean
        get() =
            this == POSTING_ORIGINAL ||
                this == WAITING_FOR_PROPOSAL ||
                this == WAITING_FOR_ORIGINAL ||
                this == PROCESSING_ORIGINAL ||
                this == PROPOSAL_SENT
}

data class PayjoinSenderSessionSummary(
    val sessionId: String,
    val walletId: String,
    val status: PayjoinSessionStatus,
    val recipientAddress: String,
    val amountSats: ULong,
    val originalFeeSats: Long,
    val proposedFeeSats: Long? = null,
    val feeRateSatPerVb: Double,
    val label: String? = null,
    val payjoinRequired: Boolean = false,
    val originalTxid: String,
    val finalTxid: String? = null,
    val createdAtMs: Long,
    val expiresAtMs: Long? = null,
    val fallbackAvailable: Boolean = true,
    val requiresSpendAuth: Boolean = false,
    val errorMessage: String? = null,
)

data class PayjoinReceiverSessionSummary(
    val sessionId: String,
    val walletId: String,
    val status: PayjoinSessionStatus,
    val receiveAddress: String,
    val amountSats: ULong? = null,
    val pjUri: String,
    val finalTxid: String? = null,
    val createdAtMs: Long,
    val expiresAtMs: Long,
    val fallbackAvailable: Boolean = false,
    /**
     * True while spend auth is required before the receiver may co-sign the proposal
     * (spend PIN/biometric enabled and this unlocked session has not confirmed yet).
     */
    val requiresSpendAuth: Boolean = false,
    val errorMessage: String? = null,
)

data class PayjoinUiState(
    val isCreatingReceiveSession: Boolean = false,
    val isSendingPayjoin: Boolean = false,
    val activeSenderSession: PayjoinSenderSessionSummary? = null,
    val activeReceiverSession: PayjoinReceiverSessionSummary? = null,
    val lastError: String? = null,
) {
    val hasActiveSession: Boolean
        get() =
            (activeSenderSession != null && !activeSenderSession.status.isTerminal) ||
                (activeReceiverSession != null && !activeReceiverSession.status.isTerminal)
}

data class PayjoinSenderBroadcastResult(
    val txid: String,
    val senderFeeSats: Long,
    val totalTxFeeSats: Long? = null,
)

/**
 * Parsed BIP21 URI details preserving raw BIP77 Payjoin parameters (`pj=` / `req-pj=`).
 *
 * Standard `URLDecoder.decode` converts `+` into `' '`, which corrupts BIP77 fragment
 * separators (`#RK1...+OH1...+EX1...`). [PayjoinUriParser] decodes `+` as literal `+`
 * (`%2B`) so v2 endpoints survive intact.
 */
data class ParsedPayjoinBip21(
    val rawUri: String,
    val address: String,
    val amountSats: Long? = null,
    val label: String? = null,
    val message: String? = null,
    val pjEndpoint: String? = null,
    val payjoinRequired: Boolean = false,
    val disableOutputSubstitution: Boolean = false,
) {
    val hasPayjoin: Boolean
        get() = !pjEndpoint.isNullOrBlank()
}

object PayjoinUriParser {
    fun parse(input: String): ParsedPayjoinBip21? {
        val trimmed = input.trim()
        if (!trimmed.lowercase(Locale.US).startsWith("bitcoin:")) return null

        val withoutScheme = trimmed.substring(8)
        val mainAndFragment = withoutScheme.split("#", limit = 2)
        val uriLevelFragment = mainAndFragment.getOrNull(1)
        val parts = mainAndFragment[0].split("?", limit = 2)
        val address = parts[0].trim()
        if (address.isEmpty()) return null
        if (parts.size == 1) {
            return ParsedPayjoinBip21(rawUri = trimmed, address = address)
        }

        val rawQuery = parts[1]
        val params = mutableMapOf<String, String>()
        for (entry in rawQuery.split("&")) {
            if (entry.isEmpty()) continue
            val kv = entry.split("=", limit = 2)
            val key = kv[0].lowercase(Locale.US)
            if (key.isEmpty()) continue
            if (params.containsKey(key)) {
                throw IllegalArgumentException("Duplicate '$key' parameter in BIP21 URI")
            }
            val rawVal = if (kv.size > 1) kv[1] else ""
            params[key] = decodeRfc3986Component(rawVal)
        }

        val hasReqPjKey = params.containsKey("req-pj")
        val hasOptPjKey = params.containsKey("pj")
        if (hasReqPjKey && hasOptPjKey) {
            throw IllegalArgumentException("Duplicate 'pj' parameter in BIP21 URI")
        }
        val reqPj = params["req-pj"]?.takeIf { it.isNotBlank() }
        val optPj = params["pj"]?.takeIf { it.isNotBlank() }
        val basePj = reqPj ?: optPj
        val fullPj =
            if (basePj != null && uriLevelFragment != null && !basePj.contains('#')) {
                "$basePj#$uriLevelFragment"
            } else {
                basePj
            }
        val pjosDisabled = params["pjos"] == "0"
        val canonicalRawUri = normalizeSchemePrefix(trimmed)

        return ParsedPayjoinBip21(
            rawUri = canonicalRawUri,
            address = address,
            amountSats = params["amount"]?.let(::parseExactBtcToSats),
            label = BitcoinUtils.sanitizeExternalLabel(params["label"]),
            message = BitcoinUtils.sanitizeExternalLabel(params["message"]),
            pjEndpoint = fullPj?.takeIf(::isPlausiblePayjoinEndpoint),
            payjoinRequired = hasReqPjKey,
            disableOutputSubstitution = pjosDisabled,
        )
    }

    fun isPlausiblePayjoinEndpoint(endpoint: String): Boolean {
        val cleaned = endpoint.trim()
        val lower = cleaned.lowercase(Locale.US)
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) return false
        val withoutScheme = cleaned.substringAfter("://", "")
        val hostPort = withoutScheme.substringBefore('/').substringBefore('#').substringBefore('?')
        val host = hostPort.substringBefore(':').lowercase(Locale.US)
        if (host.isBlank() || host.contains(' ')) return false
        if (lower.startsWith("http://") && !host.endsWith(".onion")) return false
        return true
    }

    /**
     * Rebuilds or updates the `amount=` parameter on a raw BIP21 Payjoin URI while
     * preserving the exact `pj=` / `req-pj=` / `pjos=` parameters and fragments.
     */
    fun withAmountSats(
        rawUri: String,
        amountSats: ULong,
    ): String {
        val trimmed = normalizeSchemePrefix(rawUri.trim())
        if (!trimmed.startsWith("bitcoin:")) return rawUri
        val btcText = BigDecimal.valueOf(amountSats.toLong(), 8).stripTrailingZeros().toPlainString()
        val withoutScheme = trimmed.substring(8)
        val fragmentSplit = withoutScheme.split("#", limit = 2)
        val fragmentSuffix = fragmentSplit.getOrNull(1)?.let { "#$it" }.orEmpty()
        val pathAndQuery = fragmentSplit[0].split("?", limit = 2)
        val address = pathAndQuery[0]
        if (pathAndQuery.size == 1) {
            return "bitcoin:$address?amount=$btcText$fragmentSuffix"
        }
        val kept =
            pathAndQuery[1]
                .split("&")
                .filter { it.isNotBlank() && !it.lowercase(Locale.US).startsWith("amount=") }
        val updatedQuery = (listOf("amount=$btcText") + kept).joinToString("&")
        return "bitcoin:$address?$updatedQuery$fragmentSuffix"
    }

    /**
     * Converts a parsed Payjoin BIP21 URI (including `req-pj=`) into a URI string
     * accepted by `org.payjoindevkit.Uri.parse(...)`, with the exact [amountSats].
     *
     * `payjoin-ffi` only recognizes `pj=` and `pjos=`, so `req-pj=` is normalized
     * to `pj=` here while callers track `payjoinRequired` separately.
     */
    fun toPayjoinKitUri(
        rawUri: String,
        amountSats: ULong,
    ): String {
        val withAmount = withAmountSats(rawUri, amountSats)
        val trimmed = normalizeSchemePrefix(withAmount.trim())
        if (!trimmed.startsWith("bitcoin:")) return withAmount
        val withoutScheme = trimmed.substring(8)
        val fragmentSplit = withoutScheme.split("#", limit = 2)
        val fragmentSuffix = fragmentSplit.getOrNull(1)?.let { "#$it" }.orEmpty()
        val pathAndQuery = fragmentSplit[0].split("?", limit = 2)
        if (pathAndQuery.size == 1) return withAmount
        val address = pathAndQuery[0]
        val normalizedQuery =
            pathAndQuery[1]
                .split("&")
                .filter { it.isNotBlank() }
                .joinToString("&") { param ->
                    val idx = param.indexOf('=')
                    if (idx > 0 && param.substring(0, idx).equals("req-pj", ignoreCase = true)) {
                        "pj=${param.substring(idx + 1)}"
                    } else {
                        param
                    }
                }
        return "bitcoin:$address?$normalizedQuery$fragmentSuffix"
    }

    private fun normalizeSchemePrefix(uri: String): String =
        if (uri.length >= 8 && uri.substring(0, 8).equals("bitcoin:", ignoreCase = true)) {
            "bitcoin:" + uri.substring(8)
        } else {
            uri
        }

    private fun decodeRfc3986Component(raw: String): String =
        URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")

    private fun parseExactBtcToSats(raw: String): Long? {
        if (raw.length > 20 || !raw.matches(Regex("^\\d+(\\.\\d{1,8})?$"))) return null
        val btc = raw.toBigDecimalOrNull() ?: return null
        if (btc.signum() < 0 || btc > BigDecimal("21000000")) return null
        return runCatching {
            btc.setScale(8, RoundingMode.UNNECESSARY)
                .movePointRight(8)
                .longValueExact()
        }.getOrNull()
    }
}
