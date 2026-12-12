package github.aeonbtc.ibiswallet.util

/**
 * South African merchant QRs bridged to Lightning by Money Badger.
 *
 * Merchants show their existing payment provider QR (Pick n Pay, Zapper,
 * SnapScan, Scan to Pay and others). Money Badger bridges such a QR to
 * Lightning: the QR content, percent-encoded, becomes the user part of a
 * lightning address at `cryptoqr.net`, and the regular LNURL-pay flow then
 * yields a BOLT11 invoice for the rand amount. Ported from Bark 0.9.1
 * (`bark/src/money_badger.rs`, patterns after Blink's reference table) so the
 * shared send parser can route these QRs as LNURL on every rail. Mainnet
 * only - Bark serves signet/regtest from a staging host and testnet not at
 * all, and Ibis Ark/L1 sends are mainnet.
 */
internal object MoneyBadgerMerchantQr {

    private const val LNURLP_BASE = "https://cryptoqr.net/.well-known/lnurlp/"
    private const val BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    private const val BECH32_CONST = 1

    /** BIP-173 Bech32 length limit enforced by Bark (`bech32::encode::<Bech32>`). */
    private const val MAX_BECH32_LENGTH = 1023

    /**
     * True when [input] is already a Money Badger LNURL-pay endpoint URL produced by
     * [lnurlForMerchantQr], so UI re-parses remain idempotent and never double-wrap.
     */
    fun isResolvedLnurlUrl(input: String): Boolean {
        val trimmed = input.trim()
        if (!trimmed.startsWith(LNURLP_BASE, ignoreCase = true)) return false
        if (trimmed.length <= LNURLP_BASE.length) return false
        if (trimmed.any { it.isWhitespace() }) return false
        return bech32LengthForUrl(trimmed) <= MAX_BECH32_LENGTH
    }

    /** Returns the LNURL-pay URL for a merchant QR, or null when no format matches. */
    fun lnurlForMerchantQr(content: String): String? {
        val trimmed = content.trim()
        if (trimmed.isEmpty() || isResolvedLnurlUrl(trimmed)) return null
        val identifier = IDENTIFIERS.firstNotNullOfOrNull { it(trimmed) } ?: return null
        val url = LNURLP_BASE + strictUriEncode(identifier)
        return url.takeIf { bech32LengthForUrl(it) <= MAX_BECH32_LENGTH }
    }

    /**
     * Encodes an `http(s)://` LNURL-pay URL into lowercase BIP-173 Bech32 (`lnurl1...`)
     * as expected by `bark::lnurllib::lnurl::LnUrl::from_str`.
     */
    fun encodeLnurlBech32(url: String): String {
        val data = convertBytesTo5Bit(url.trim().toByteArray(Charsets.UTF_8))
        val hrp = "lnurl"
        val values = hrpExpand(hrp) + data + List(6) { 0 }
        val polymod = polymod(values) xor BECH32_CONST
        val checksum = (0 until 6).map { i -> (polymod shr (5 * (5 - i))) and 31 }
        return buildString(hrp.length + 1 + data.size + 6) {
            append(hrp).append('1')
            for (v in data) append(BECH32_CHARSET[v])
            for (v in checksum) append(BECH32_CHARSET[v])
        }
    }

    private fun bech32LengthForUrl(url: String): Int {
        val byteCount = url.toByteArray(Charsets.UTF_8).size
        val dataChars = (byteCount * 8 + 4) / 5
        // "lnurl" (5) + '1' (1) + dataChars + checksum (6)
        return 5 + 1 + dataChars + 6
    }

    private fun convertBytesTo5Bit(data: ByteArray): List<Int> {
        var acc = 0
        var bits = 0
        val result = ArrayList<Int>((data.size * 8 + 4) / 5)
        for (byte in data) {
            acc = (acc shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                result.add((acc shr bits) and 31)
            }
        }
        if (bits > 0) {
            result.add((acc shl (5 - bits)) and 31)
        }
        return result
    }

    private fun hrpExpand(hrp: String): List<Int> =
        hrp.map { it.code ushr 5 } + 0 + hrp.map { it.code and 31 }

    private fun polymod(values: List<Int>): Int {
        val generators = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)
        var chk = 1
        for (value in values) {
            val top = chk ushr 25
            chk = ((chk and 0x1ffffff) shl 5) xor value
            for (i in 0 until 5) {
                if (((top ushr i) and 1) != 0) {
                    chk = chk xor generators[i]
                }
            }
        }
        return chk
    }

    /** Percent-encodes every byte outside the RFC 3986 unreserved set (`/`, `?`, `%` included). */
    private fun strictUriEncode(value: String): String {
        val unreserved = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"
        val out = StringBuilder(value.length)
        for (byte in value.toByteArray(Charsets.UTF_8)) {
            val b = byte.toInt() and 0xFF
            val ch = b.toChar()
            if (ch in unreserved) {
                out.append(ch)
            } else {
                out.append('%').append("%02X".format(b))
            }
        }
        return out.toString()
    }

    private fun containsNeedle(content: String, needle: String): String? =
        content.takeIf { it.indexOf(needle, ignoreCase = true) >= 0 }

    /** Zapper URL (`zapper.com`) or `<digits>.zap.pe` host. */
    private fun zapper(content: String): String? {
        containsNeedle(content, "zapper.com")?.let { return it }
        var from = 0
        while (true) {
            val pos = content.indexOf(".zap.pe", from, ignoreCase = true)
            if (pos < 0) return null
            if (pos > 0 && content[pos - 1] in '0'..'9') return content
            from = pos + 1
        }
    }

    /** `SK-<digits>-<23 digits>` Standard Bank Scan to Pay reference (23 digits kept). */
    private fun scantopayReference(content: String): String? {
        var from = 0
        while (true) {
            val start = content.indexOf("SK-", from, ignoreCase = true)
            if (start < 0) return null
            val rest = content.substring(start + 3)
            val digits1 = rest.takeWhile { it in '0'..'9' }.length
            val after = rest.substring(digits1)
            if (digits1 >= 1 && after.startsWith('-')) {
                val digits2 = after.substring(1).takeWhile { it in '0'..'9' }.length
                if (digits2 >= 23) {
                    return content.substring(start, start + 3 + digits1 + 1 + 23)
                }
            }
            from = start + 1
        }
    }

    /** `CRSTPC-<d>-<d>-<d>-<d>-<d>` Servest parking reference. */
    private fun servestParking(content: String): String? {
        var from = 0
        while (true) {
            val start = content.indexOf("CRSTPC-", from, ignoreCase = true)
            if (start < 0) return null
            var end = start + 7
            var matched = true
            for (group in 0 until 5) {
                val digits = content.substring(end).takeWhile { it in '0'..'9' }.length
                if (digits == 0) {
                    matched = false
                    break
                }
                end += digits
                if (group < 4) {
                    if (end >= content.length || content[end] != '-') {
                        matched = false
                        break
                    }
                    end += 1
                }
            }
            if (matched) return content.substring(start, end)
            from = start + 1
        }
    }

    /** Generic Pay@ code shape `XX/XXXX/<20 chars>` (2/4/20 Unicode scalar chars around the slashes). */
    private fun payatGeneric(content: String): String? {
        fun dot(cp: Int): Boolean =
            cp != '\n'.code && cp != '\r'.code && cp != 0x2028 && cp != 0x2029

        val starts = IntArray(content.codePointCount(0, content.length))
        val cps = IntArray(starts.size)
        var offset = 0
        var count = 0
        while (offset < content.length) {
            val cp = content.codePointAt(offset)
            starts[count] = offset
            cps[count] = cp
            count++
            offset += Character.charCount(cp)
        }
        val slash = '/'.code
        for (w in 0..count - 28) {
            if (
                dot(cps[w]) && dot(cps[w + 1]) && cps[w + 2] == slash &&
                (3..6).all { dot(cps[w + it]) } && cps[w + 7] == slash &&
                (8..27).all { dot(cps[w + it]) }
            ) {
                val end = if (w + 28 == count) content.length else starts[w + 28]
                return content.substring(starts[w], end)
            }
        }
        return null
    }

    /** Scan to Pay code of exactly ten digits. */
    private fun scantopayTenDigits(content: String): String? =
        content.takeIf { it.length == 10 && it.all { c -> c in '0'..'9' } }

    /** Known merchant formats in Bark/Blink order; first match wins. */
    private val IDENTIFIERS: List<(String) -> String?> = listOf(
        { content -> containsNeedle(content, "za.co.electrum.picknpay") },
        { content -> containsNeedle(content, "za.co.ecentric") },
        { content -> containsNeedle(content, "wigroup.co") ?: containsNeedle(content, "yoyogroup.co") },
        { content -> zapper(content) },
        { content -> containsNeedle(content, "payat.io") },
        { content -> containsNeedle(content, "paynow.netcash.co.za") },
        { content -> containsNeedle(content, "paynow.sagepay.co.za") },
        { content -> scantopayReference(content) },
        { content -> containsNeedle(content, "transactionjunction.co.za") },
        { content -> servestParking(content) },
        { content -> payatGeneric(content) },
        { content -> containsNeedle(content, "scantopay.io") },
        { content -> scantopayTenDigits(content) },
        { content -> containsNeedle(content, "snapscan") },
    )
}
