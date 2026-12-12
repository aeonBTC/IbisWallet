package github.aeonbtc.ibiswallet.data.payjoin

import github.aeonbtc.ibiswallet.util.ServerUrlValidator
import java.net.URI
import java.util.Locale

object PayjoinEndpointValidator {
    data class ValidatedEndpoint(
        val normalizedUrl: String,
        val host: String,
        val port: Int,
        val isOnion: Boolean,
        val isHttps: Boolean,
    )

    fun validateEndpoint(rawUrl: String?): ValidatedEndpoint? {
        val trimmed = rawUrl?.trim()?.trimEnd('/').orEmpty()
        if (trimmed.isBlank()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.US) ?: return null
        if (scheme != "https" && scheme != "http") return null
        if (!uri.userInfo.isNullOrEmpty()) return null
        if (!uri.rawQuery.isNullOrEmpty() || !uri.rawFragment.isNullOrEmpty()) return null

        val host = uri.host?.lowercase(Locale.US)?.trim() ?: return null
        if (host.isBlank()) return null
        val isOnion = host.endsWith(".onion")
        if (scheme == "http" && !isOnion) return null

        val port =
            if (uri.port != -1) {
                uri.port
            } else if (scheme == "https") {
                443
            } else {
                80
            }
        if (port !in 1..65535) return null
        if (ServerUrlValidator.validateHostAndPort(host, port) != null) return null

        val defaultPort = (scheme == "https" && port == 443) || (scheme == "http" && port == 80)
        val portSuffix = if (defaultPort) "" else ":$port"
        val cleanPath = uri.rawPath?.trimEnd('/').orEmpty()
        return ValidatedEndpoint(
            normalizedUrl = "$scheme://$host$portSuffix$cleanPath",
            host = host,
            port = port,
            isOnion = isOnion,
            isHttps = scheme == "https",
        )
    }

    /**
     * OHTTP privacy requires the relay and directory to be operated independently on
     * clearnet so the directory cannot correlate client IP addresses with mailbox IDs.
     */
    fun isRelayDistinctFromDirectory(
        relayUrl: String,
        directoryUrl: String,
    ): Boolean {
        val relay = validateEndpoint(relayUrl) ?: return false
        val directory = validateEndpoint(directoryUrl) ?: return false
        if (relay.isOnion || directory.isOnion) return true
        return !relay.host.equals(directory.host, ignoreCase = true)
    }

    fun isOnionUrl(url: String?): Boolean = validateEndpoint(url)?.isOnion == true
}
