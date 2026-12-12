package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.ArkDefaults
import java.net.URI

/**
 * Links to an Ark explorer's Bark pages.
 *
 * rbitcoin.space indexes VTXOs, not Arkoor transaction ids: a VTXO is looked up by
 * `<txid>:<vout>`, the outpoint of its last exit transaction. Its Bark page asks the
 * Ark server it is configured with (the default Second mainnet ASP on rbitcoin.space).
 */
object ArkExplorer {
    const val BASE_URL: String = ArkDefaults.EXPLORER_URL
    const val ONION_BASE_URL: String = ArkDefaults.EXPLORER_ONION

    private const val BARK_VTXO_PATH: String = "/ark/bark/vtxo"
    private val VTXO_ID_REGEX = Regex("^[0-9a-fA-F]{64}:[0-9]{1,10}$")

    /** Canonical `txid:vout` VTXO id, or null when [value] is not a Bark VTXO outpoint. */
    fun normalizeVtxoId(value: String?): String? {
        val id = value?.trim().orEmpty()
        if (!VTXO_ID_REGEX.matches(id)) return null
        val vout = id.substringAfter(':').toUIntOrNull() ?: return null
        return "${id.substringBefore(':').lowercase()}:$vout"
    }

    /** Explorer base URL with trailing slashes removed, or "" when [value] is blank. */
    fun normalizeBaseUrl(value: String?): String = value?.trim()?.trimEnd('/').orEmpty()

    /** Explorer page for [vtxoId] under [baseUrl], or null when either side is unusable. */
    fun vtxoUrl(
        baseUrl: String?,
        vtxoId: String?,
    ): String? {
        val base = normalizeBaseUrl(baseUrl).takeIf { it.isNotBlank() } ?: return null
        val id = normalizeVtxoId(vtxoId) ?: return null
        return "$base$BARK_VTXO_PATH/$id"
    }

    /** True when [url] targets a Tor onion service. */
    fun isOnionUrl(url: String): Boolean =
        try {
            URI(url).host?.endsWith(".onion", ignoreCase = true) == true
        } catch (_: Exception) {
            url.contains(".onion", ignoreCase = true)
        }
}
