package github.aeonbtc.ibiswallet.util

import android.content.Context
import github.aeonbtc.ibiswallet.R
import java.net.InetAddress
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder
import java.util.Locale

/**
 * Validates user-provided HTTP server base URLs without resolving DNS.
 */
object ServerUrlValidator {
    private val dnsLabelRegex = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")
    private val onionServiceRegex = Regex("^(?:[a-z2-7]{16}|[a-z2-7]{56})$")

    fun validate(url: String, context: Context? = null): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return msg(context, R.string.server_url_err_empty, "URL cannot be empty")

        val uri =
            try {
                URI(trimmed)
            } catch (_: URISyntaxException) {
                return msg(context, R.string.server_url_err_invalid, "URL is invalid")
            } catch (_: IllegalArgumentException) {
                return msg(context, R.string.server_url_err_invalid, "URL is invalid")
            }

        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "http" && scheme != "https") {
            return msg(context, R.string.server_url_err_scheme, "URL must start with http:// or https://")
        }

        val serverUri =
            try {
                uri.parseServerAuthority()
            } catch (_: URISyntaxException) {
                return msg(context, R.string.server_url_err_host_port, "URL host or port is invalid")
            }

        if (serverUri.rawUserInfo != null) {
            return msg(context, R.string.server_url_err_credentials, "URL cannot include credentials")
        }
        if (serverUri.rawQuery != null) {
            return msg(context, R.string.server_url_err_query, "URL cannot include query parameters")
        }
        if (serverUri.rawFragment != null) {
            return msg(context, R.string.server_url_err_fragment, "URL cannot include a fragment")
        }

        val rawAuthority = serverUri.rawAuthority
        if (rawAuthority.isNullOrBlank()) {
            return msg(context, R.string.server_url_err_host_required, "URL must include a host")
        }
        if (hasInvalidPort(rawAuthority, serverUri.port)) {
            return msg(context, R.string.server_url_err_port, "URL port is invalid")
        }

        val host = serverUri.host ?: return msg(context, R.string.server_url_err_host, "URL host is invalid")
        if (!isValidHost(host)) return msg(context, R.string.server_url_err_host, "URL host is invalid")

        return validatePath(serverUri, context)
    }

    fun normalize(url: String): String = url.trim()

    /**
     * Canonical bare host for socket/TLS use. Handles bracketed and bare IPv6,
     * strips an accidental `:port` only when it is unambiguous, and never
     * truncates an IPv6 literal at its first colon.
     */
    fun canonicalHost(raw: String): String {
        val hostAndMaybePort =
            raw.trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
        if (hostAndMaybePort.startsWith("[")) {
            val end = hostAndMaybePort.indexOf(']')
            if (end > 0) return hostAndMaybePort.substring(1, end)
        }
        return if (hostAndMaybePort.count { it == ':' } == 1) {
            hostAndMaybePort.substringBefore(':')
        } else {
            hostAndMaybePort
        }
    }

    /** Bracketed form for a URL authority when [host] is an IPv6 literal. */
    fun formatHostForUrl(host: String): String {
        val bare = host.removeSurrounding("[", "]")
        return if (bare.contains(':') && !bare.startsWith("[")) "[$bare]" else bare
    }

    /**
     * Validate a bare host (no scheme) and optional port. Used for Electrum and
     * Liquid Electrum servers, which are persisted as host + port pairs rather
     * than full URLs.
     *
     * Returns null on success, otherwise a short error string. Accepts
     * IPv4/IPv6 literals, DNS hostnames, and v2/v3 .onion addresses. Rejects
     * whitespace, control characters, embedded credentials, and ports outside
     * 1..65535.
     */
    fun validateHostAndPort(host: String, port: Int, context: Context? = null): String? {
        val trimmed = host.trim()
        if (trimmed.isEmpty()) return msg(context, R.string.server_host_err_empty, "Host cannot be empty")
        if (port !in 1..MAX_PORT) return msg(context, R.string.server_host_err_port, "Port is invalid")
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) {
            return msg(context, R.string.server_host_err_chars, "Host contains invalid characters")
        }
        if (trimmed.contains('/') || trimmed.contains('@') || trimmed.contains('\\') || trimmed.contains('?') || trimmed.contains('#')) {
            return msg(
                context,
                R.string.server_host_err_path,
                "Host must not contain path, credentials, or query",
            )
        }
        return if (isValidHost(trimmed)) null else msg(context, R.string.server_host_err_invalid, "Host is invalid")
    }

    /**
     * Remove whitespace from a host or port field. Server addresses and ports
     * never contain spaces, so pasted values (and legacy entries) should be
     * usable instead of failing validation after the fact.
     */
    fun stripSpaces(value: String): String =
        value.filterNot { it.isWhitespace() || Character.isSpaceChar(it) }

    private fun isValidHost(host: String): Boolean {
        val normalized = host.trim().removeSurrounding("[", "]").removeSuffix(".")
        if (normalized.isEmpty()) return false
        if (normalized.any { it.isWhitespace() || it.isISOControl() }) return false
        if (normalized.contains('%')) return false

        val lower = normalized.lowercase(Locale.US)
        return lower == "localhost" ||
            isValidIpv4Literal(lower) ||
            isValidIpv6Literal(lower) ||
            isValidOnionHost(lower) ||
            !lower.endsWith(".onion") && isValidDnsHostname(lower)
    }

    private fun isValidIpv4Literal(host: String): Boolean {
        val parts = host.split(".")
        if (parts.size != 4) return false

        return parts.all { part ->
            part.isNotEmpty() &&
                part.all { it.isDigit() } &&
                part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    private fun isValidIpv6Literal(host: String): Boolean {
        if (!host.contains(':')) return false

        return try {
            InetAddress.getByName(host).hostAddress?.contains(':') == true
        } catch (_: Exception) {
            false
        }
    }

    private fun isValidOnionHost(host: String): Boolean {
        val labels = host.split(".")
        if (labels.size != 2 || labels[1] != "onion") return false

        return onionServiceRegex.matches(labels[0])
    }

    private fun isValidDnsHostname(host: String): Boolean {
        if (host.length > MAX_DNS_HOST_LENGTH) return false
        val labels = host.split(".")
        if (labels.any { it.isEmpty() || it.length > MAX_DNS_LABEL_LENGTH }) return false
        if (labels.last().all { it.isDigit() }) return false

        return labels.all { dnsLabelRegex.matches(it) }
    }

    private fun hasInvalidPort(
        rawAuthority: String,
        parsedPort: Int,
    ): Boolean {
        if (parsedPort == 0 || parsedPort > MAX_PORT) return true

        val portText =
            if (rawAuthority.startsWith("[")) {
                val closingBracket = rawAuthority.indexOf(']')
                if (closingBracket == -1) return true
                val suffix = rawAuthority.substring(closingBracket + 1)
                when {
                    suffix.isEmpty() -> null
                    suffix.startsWith(":") -> suffix.drop(1)
                    else -> return true
                }
            } else {
                val colonCount = rawAuthority.count { it == ':' }
                when (colonCount) {
                    0 -> null
                    1 -> rawAuthority.substringAfter(':')
                    else -> null
                }
            }

        if (portText == null) return false
        val port = portText.toIntOrNull() ?: return true
        return port !in 1..MAX_PORT
    }

    private fun validatePath(uri: URI, context: Context?): String? {
        val rawPath = uri.rawPath ?: return null
        if (rawPath.isEmpty()) return null
        if (!rawPath.startsWith("/")) {
            return msg(context, R.string.server_url_err_path, "URL path is invalid")
        }
        if (rawPath.contains('\\')) {
            return msg(context, R.string.server_url_err_path, "URL path is invalid")
        }

        rawPath.split("/").forEach { segment ->
            val decodedSegment =
                try {
                    URLDecoder.decode(segment, Charsets.UTF_8.name())
                } catch (_: IllegalArgumentException) {
                    return msg(context, R.string.server_url_err_path, "URL path is invalid")
                }

            if (decodedSegment == "." || decodedSegment == "..") {
                return msg(
                    context,
                    R.string.server_url_err_path_traversal,
                    "URL path cannot contain traversal segments",
                )
            }
            if (decodedSegment.contains('/') || decodedSegment.contains('\\')) {
                return msg(context, R.string.server_url_err_path, "URL path is invalid")
            }
        }

        return null
    }

    private fun msg(context: Context?, resId: Int, fallback: String): String =
        context?.getString(resId) ?: fallback

    private const val MAX_DNS_LABEL_LENGTH = 63
    private const val MAX_DNS_HOST_LENGTH = 253
    private const val MAX_PORT = 65535
}
