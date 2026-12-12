package github.aeonbtc.ibiswallet.util

import android.content.Context
import fr.acinq.lightning.wire.OfferTypes
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.model.Layer2Provider
import github.aeonbtc.ibiswallet.data.model.LightningNodeConnectionType
import github.aeonbtc.ibiswallet.data.model.WalletLayer
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinUriParser
import github.aeonbtc.ibiswallet.viewmodel.SendScreenDraft
import lwk.Payment
import lwk.PaymentKind
import java.math.BigDecimal
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

internal sealed interface ParsedSendRecipient {
    val rawInput: String

    data class Empty(
        override val rawInput: String = "",
    ) : ParsedSendRecipient

    data class Bitcoin(
        override val rawInput: String,
        val address: String,
        val amountSats: Long? = null,
        val label: String? = null,
        val message: String? = null,
        val payjoinUri: String? = null,
        val payjoinRequired: Boolean = false,
    ) : ParsedSendRecipient

    data class Liquid(
        override val rawInput: String,
        val address: String,
        val amountSats: Long? = null,
        val label: String? = null,
        val message: String? = null,
        val assetId: String? = null,
    ) : ParsedSendRecipient

    data class Spark(
        override val rawInput: String,
        val paymentRequest: String,
        val amountSats: Long? = null,
        val label: String? = null,
    ) : ParsedSendRecipient

    data class Ark(
        override val rawInput: String,
        val address: String,
        val amountSats: Long? = null,
        val label: String? = null,
    ) : ParsedSendRecipient

    data class Lightning(
        override val rawInput: String,
        val paymentInput: String,
        val kind: LightningKind,
        val amountSats: Long? = null,
        val fallbackBitcoin: Bitcoin? = null,
    ) : ParsedSendRecipient

    data class UnsupportedLightning(
        override val rawInput: String,
        val errorMessage: String,
        val fallbackBitcoin: Bitcoin? = null,
    ) : ParsedSendRecipient

    data class Unknown(
        override val rawInput: String,
        val errorMessage: String,
    ) : ParsedSendRecipient
}

internal enum class LightningKind {
    BOLT11,
    BOLT12,
    LNURL,
}

internal data class SendRouteResolution(
    val route: WalletLayer,
    val draft: SendScreenDraft,
    val recipient: ParsedSendRecipient,
)

private const val LAYER2_DEFAULT_FEE_RATE = 0.1

/**
 * Canonical key for Spark on-chain deposit address labels.
 * Strips BIP21 wrappers so labels stay attached to the bare address.
 */
fun normalizeSparkAddressLabelRef(addressOrRequest: String): String {
    val trimmed = addressOrRequest.trim()
    if (trimmed.isEmpty()) return trimmed
    return when (val parsed = parseSendRecipient(trimmed)) {
        is ParsedSendRecipient.Bitcoin -> parsed.address
        else ->
            if (trimmed.startsWith("bitcoin:", ignoreCase = true)) {
                trimmed.substringAfter(':').substringBefore('?').trim()
            } else {
                trimmed
            }
    }
}

internal fun parseSendRecipient(
    input: String,
    context: Context? = null,
): ParsedSendRecipient {
    return try {
        parseSendRecipientInternal(input, context)
    } catch (e: Exception) {
        ParsedSendRecipient.Unknown(
            rawInput = input.trim(),
            errorMessage =
                e.message?.takeIf { it.isNotBlank() }
                    ?: context?.getString(R.string.send_err_invalid_payment_uri)
                    ?: "Invalid payment URI",
        )
    }
}

private fun parseSendRecipientInternal(
    input: String,
    context: Context? = null,
): ParsedSendRecipient {
    fun s(id: Int, fallback: String): String = context?.getString(id) ?: fallback
    val trimmed = normalizePaymentUriInput(input.trim())
    if (trimmed.isEmpty()) {
        return ParsedSendRecipient.Empty()
    }
    val bip353Address = normalizedBip353Address(trimmed)
    parseSilentPaymentRecipient(trimmed)?.let { return it }

    BitcoinUtils.unsupportedNonMainnetReason(trimmed)?.let {
        return ParsedSendRecipient.Unknown(
            rawInput = trimmed,
            errorMessage = it,
        )
    }

    BitcoinUtils.unsupportedNonMainnetLiquidReason(trimmed)?.let {
        return ParsedSendRecipient.Unknown(
            rawInput = trimmed,
            errorMessage = it,
        )
    }

    if (trimmed.startsWith("tark1", ignoreCase = true)) {
        return ParsedSendRecipient.Unknown(
            rawInput = trimmed,
            errorMessage =
                context?.getString(R.string.ark_error_testnet_address)
                    ?: "Testnet Ark addresses are not supported",
        )
    }

    if (trimmed.startsWith("ark1", ignoreCase = true)) {
        val address = trimmed.substringBefore('?').trim()
        val queryParams =
            try {
                parseUriQueryParameters(trimmed)
            } catch (_: IllegalArgumentException) {
                emptyMap()
            }
        return ParsedSendRecipient.Ark(
            rawInput = trimmed,
            address = address,
            amountSats = queryParams["amount"]?.let(::parseBitcoinAmountToSats),
            label = queryParams["label"]?.takeIf { it.isNotBlank() },
        )
    }

    if (isValidBitcoinAddress(trimmed)) {
        return ParsedSendRecipient.Bitcoin(
            rawInput = trimmed,
            address = trimmed,
        )
    }

    val needsUriQueryParams =
        trimmed.startsWith("bitcoin:", ignoreCase = true) ||
            trimmed.startsWith("liquid:", ignoreCase = true) ||
            trimmed.startsWith("liquidnetwork:", ignoreCase = true) ||
            trimmed.startsWith("spark:", ignoreCase = true) ||
            trimmed.startsWith("spark1", ignoreCase = true) ||
            trimmed.startsWith("sparkinvoice", ignoreCase = true)
    val queryParams =
        if (needsUriQueryParams) {
            try {
                parseUriQueryParameters(trimmed, context)
            } catch (e: IllegalArgumentException) {
                return ParsedSendRecipient.Unknown(
                    rawInput = trimmed,
                    errorMessage = e.message ?: s(R.string.send_err_invalid_payment_uri, "Invalid payment URI"),
                )
            }
        } else {
            emptyMap()
        }
    parseSilentPaymentUri(trimmed, queryParams)?.let { return it }
    val payment = parsePayment(trimmed)

    if (payment == null) {
        parseOpaqueBitcoinRecipient(trimmed, queryParams)?.let { return it }
        parseOpaqueLiquidRecipient(trimmed, queryParams)?.let { return it }
        parseSparkRecipient(trimmed, queryParams)?.let { return it }
        if (bip353Address != null) {
            return ParsedSendRecipient.Lightning(
                rawInput = trimmed,
                paymentInput = bip353Address,
                kind = LightningKind.BOLT12,
            )
        }
        // South African Money Badger merchant QRs (Bark 0.9.1): bridge to LNURL-pay,
        // and keep already-resolved cryptoqr.net LNURL URLs idempotent across UI re-parses.
        if (MoneyBadgerMerchantQr.isResolvedLnurlUrl(trimmed)) {
            return ParsedSendRecipient.Lightning(
                rawInput = trimmed,
                paymentInput = trimmed,
                kind = LightningKind.LNURL,
            )
        }
        MoneyBadgerMerchantQr.lnurlForMerchantQr(trimmed)?.let { lnurl ->
            return ParsedSendRecipient.Lightning(
                rawInput = trimmed,
                paymentInput = lnurl,
                kind = LightningKind.LNURL,
            )
        }
        return ParsedSendRecipient.Unknown(
            rawInput = trimmed,
            errorMessage = s(R.string.send_err_unsupported_format, "Unsupported payment format"),
        )
    }

    return when (payment.kind()) {
        PaymentKind.BITCOIN_ADDRESS -> {
            val address = payment.bitcoinAddress()?.toString().orEmpty()
            BitcoinUtils.unsupportedNonMainnetReason(address)?.let {
                ParsedSendRecipient.Unknown(
                    rawInput = trimmed,
                    errorMessage = it,
                )
            } ?: ParsedSendRecipient.Bitcoin(
                rawInput = trimmed,
                address = address,
            )
        }
        PaymentKind.BIP21 -> {
            val bip21 = payment.bip21()
                ?: return ParsedSendRecipient.Unknown(
                    trimmed,
                    s(R.string.loc_04536bb4, "Invalid Bitcoin address"),
                )
            val bip21Address = bip21.address().toString()
            BitcoinUtils.unsupportedNonMainnetReason(bip21Address)?.let {
                return ParsedSendRecipient.Unknown(
                    rawInput = trimmed,
                    errorMessage = it,
                )
            }
            val pjParsed = PayjoinUriParser.parse(trimmed)
            val fallbackBitcoin =
                ParsedSendRecipient.Bitcoin(
                    rawInput = trimmed,
                    address = bip21Address,
                    amountSats = bip21.amount().toLongFitting(),
                    label = bip21.label(),
                    message = bip21.message(),
                    payjoinUri = pjParsed?.takeIf { it.hasPayjoin }?.rawUri,
                    payjoinRequired = pjParsed?.payjoinRequired == true,
                )

            val bolt12Offer =
                queryParams["lno"]?.takeIf { it.isNotBlank() }
                    ?: queryParams["offer"]?.takeIf { it.isNotBlank() }
                    ?: bip21.offer()?.takeIf { it.isNotBlank() }
            bolt12Offer?.let { offer ->
                ParsedSendRecipient.Lightning(
                    rawInput = trimmed,
                    paymentInput = offer,
                    kind = LightningKind.BOLT12,
                    amountSats =
                        bip21.amount().toLongFitting()
                            ?: extractBolt12OfferAmountSats(offer),
                    fallbackBitcoin = fallbackBitcoin,
                )
            } ?: bip21.lightning()?.let { invoice ->
                ParsedSendRecipient.Lightning(
                    rawInput = trimmed,
                    paymentInput = invoice.toString(),
                    kind = LightningKind.BOLT11,
                    amountSats = invoice.amountMilliSatoshis()?.let(::msatsToRoundedSats),
                    fallbackBitcoin = fallbackBitcoin,
                )
            } ?: fallbackBitcoin
        }
        PaymentKind.LIQUID_ADDRESS -> {
            val address = payment.liquidAddress()?.toString().orEmpty()
            BitcoinUtils.unsupportedNonMainnetLiquidReason(address)?.let {
                return ParsedSendRecipient.Unknown(
                    rawInput = trimmed,
                    errorMessage = it,
                )
            }
            ParsedSendRecipient.Liquid(
                rawInput = trimmed,
                address = address,
            )
        }
        PaymentKind.LIQUID_BIP21 -> {
            val liquidBip21 = payment.liquidBip21()
                ?: return ParsedSendRecipient.Unknown(
                    trimmed,
                    s(R.string.loc_90285d1b, "Invalid Liquid address"),
                )
            val address = liquidBip21.address.toString()
            BitcoinUtils.unsupportedNonMainnetLiquidReason(address)?.let {
                return ParsedSendRecipient.Unknown(
                    rawInput = trimmed,
                    errorMessage = it,
                )
            }
            ParsedSendRecipient.Liquid(
                rawInput = trimmed,
                address = address,
                amountSats = liquidBip21.satoshi.toLongFitting(),
                label = queryParams["label"],
                message = queryParams["message"],
                assetId = queryParams["assetid"],
            )
        }
        PaymentKind.LIGHTNING_INVOICE -> {
            val invoice = payment.lightningInvoice()
                ?: return ParsedSendRecipient.Unknown(
                    trimmed,
                    s(R.string.send_err_unsupported_format, "Unsupported payment format"),
                )
            ParsedSendRecipient.Lightning(
                rawInput = trimmed,
                paymentInput = invoice.toString(),
                kind = LightningKind.BOLT11,
                amountSats = invoice.amountMilliSatoshis()?.let(::msatsToRoundedSats),
            )
        }
        PaymentKind.LIGHTNING_OFFER -> {
            val offer = payment.lightningOffer()
                ?: return ParsedSendRecipient.Unknown(
                    trimmed,
                    s(R.string.send_err_unsupported_format, "Unsupported payment format"),
                )
            ParsedSendRecipient.Lightning(
                rawInput = trimmed,
                paymentInput = offer,
                kind = LightningKind.BOLT12,
                amountSats = extractBolt12OfferAmountSats(offer),
            )
        }
        PaymentKind.LN_URL -> {
            val lnurlUrl = payment.lnurl()?.takeIf { it.isNotBlank() }
            if (lnurlUrl != null) {
                ParsedSendRecipient.Lightning(
                    rawInput = trimmed,
                    paymentInput = lnurlUrl,
                    kind = LightningKind.LNURL,
                )
            } else {
                ParsedSendRecipient.UnsupportedLightning(
                    rawInput = trimmed,
                    errorMessage = s(R.string.send_err_invalid_lnurl, "Invalid LNURL"),
                )
            }
        }
        PaymentKind.BIP353 -> {
            ParsedSendRecipient.Lightning(
                rawInput = trimmed,
                paymentInput = payment.bip353()?.takeIf { it.isNotBlank() } ?: bip353Address ?: trimmed,
                kind = LightningKind.BOLT12,
            )
        }
        PaymentKind.BIP321 -> {
            ParsedSendRecipient.Unknown(
                rawInput = trimmed,
                errorMessage = s(R.string.send_err_unsupported_uri, "Unsupported payment URI"),
            )
        }
    }
}

internal fun resolveSendRoute(
    input: String,
    layer1UseSats: Boolean,
    layer2UseSats: Boolean,
    isLiquidAvailable: Boolean,
): SendRouteResolution {
    return when (val parsed = parseSendRecipient(input)) {
        is ParsedSendRecipient.Bitcoin -> {
            SendRouteResolution(
                route = WalletLayer.LAYER1,
                draft = parsed.toLayer1Draft(layer1UseSats),
                recipient = parsed,
            )
        }
        is ParsedSendRecipient.Lightning -> {
            if (isLiquidAvailable) {
                SendRouteResolution(
                    route = WalletLayer.LAYER2,
                    draft = parsed.toLayer2Draft(layer2UseSats),
                    recipient = parsed,
                )
            } else {
                val fallback = parsed.fallbackBitcoin
                SendRouteResolution(
                    route = WalletLayer.LAYER1,
                    draft = fallback?.toLayer1Draft(layer1UseSats) ?: SendScreenDraft(recipientAddress = parsed.rawInput),
                    recipient = fallback ?: parsed,
                )
            }
        }
        is ParsedSendRecipient.Liquid -> {
            val route = if (isLiquidAvailable) WalletLayer.LAYER2 else WalletLayer.LAYER1
            SendRouteResolution(
                route = route,
                draft = if (route == WalletLayer.LAYER2) parsed.toLayer2Draft(layer2UseSats) else SendScreenDraft(recipientAddress = parsed.rawInput),
                recipient = parsed,
            )
        }
        is ParsedSendRecipient.Spark -> {
            val route = if (isLiquidAvailable) WalletLayer.LAYER2 else WalletLayer.LAYER1
            SendRouteResolution(
                route = route,
                draft = if (route == WalletLayer.LAYER2) parsed.toLayer2Draft(layer2UseSats) else SendScreenDraft(recipientAddress = parsed.rawInput),
                recipient = parsed,
            )
        }
        is ParsedSendRecipient.Ark -> {
            val route = if (isLiquidAvailable) WalletLayer.LAYER2 else WalletLayer.LAYER1
            SendRouteResolution(
                route = route,
                draft =
                    if (route == WalletLayer.LAYER2) {
                        parsed.toLayer2Draft(layer2UseSats)
                    } else {
                        SendScreenDraft(recipientAddress = parsed.rawInput)
                    },
                recipient = parsed,
            )
        }
        is ParsedSendRecipient.UnsupportedLightning -> {
            if (isLiquidAvailable) {
                SendRouteResolution(
                    route = WalletLayer.LAYER2,
                    draft = SendScreenDraft(recipientAddress = parsed.rawInput, feeRate = LAYER2_DEFAULT_FEE_RATE),
                    recipient = parsed,
                )
            } else {
                val fallback = parsed.fallbackBitcoin
                SendRouteResolution(
                    route = WalletLayer.LAYER1,
                    draft = fallback?.toLayer1Draft(layer1UseSats) ?: SendScreenDraft(recipientAddress = parsed.rawInput),
                    recipient = fallback ?: parsed,
                )
            }
        }
        is ParsedSendRecipient.Empty -> {
            SendRouteResolution(
                route = WalletLayer.LAYER1,
                draft = SendScreenDraft(),
                recipient = parsed,
            )
        }
        is ParsedSendRecipient.Unknown -> {
            SendRouteResolution(
                route = WalletLayer.LAYER1,
                draft = SendScreenDraft(recipientAddress = parsed.rawInput),
                recipient = parsed,
            )
        }
    }
}

internal fun isRecognizedSendInput(input: String): Boolean {
    return when (parseSendRecipient(input)) {
        is ParsedSendRecipient.Bitcoin,
        is ParsedSendRecipient.Liquid,
        is ParsedSendRecipient.Spark,
        is ParsedSendRecipient.Ark,
        is ParsedSendRecipient.Lightning,
        is ParsedSendRecipient.UnsupportedLightning,
        -> true
        else -> false
    }
}

internal fun resolveLayer2SendDraft(
    input: String,
    layer2UseSats: Boolean,
    provider: Layer2Provider? = null,
): SendScreenDraft {
    return when (val parsed = parseSendRecipient(input)) {
        is ParsedSendRecipient.Bitcoin ->
            when (provider) {
                Layer2Provider.SPARK, Layer2Provider.ARK -> parsed.toBitcoinLayer2Draft(layer2UseSats)
                else -> unsupportedLayer2Draft(parsed.rawInput)
            }
        is ParsedSendRecipient.Liquid ->
            if (provider == null || provider == Layer2Provider.LIQUID) {
                parsed.toLayer2Draft(layer2UseSats)
            } else {
                unsupportedLayer2Draft(parsed.rawInput)
            }
        is ParsedSendRecipient.Spark ->
            if (provider == null || provider == Layer2Provider.SPARK) {
                parsed.toLayer2Draft(layer2UseSats)
            } else {
                unsupportedLayer2Draft(parsed.rawInput)
            }
        is ParsedSendRecipient.Ark ->
            if (provider == null || provider == Layer2Provider.ARK) {
                parsed.toLayer2Draft(layer2UseSats)
            } else {
                unsupportedLayer2Draft(parsed.rawInput)
            }
        is ParsedSendRecipient.Lightning -> parsed.toLayer2Draft(layer2UseSats)
        is ParsedSendRecipient.UnsupportedLightning ->
            SendScreenDraft(
                recipientAddress = parsed.rawInput,
                feeRate = LAYER2_DEFAULT_FEE_RATE,
            )
        is ParsedSendRecipient.Empty -> SendScreenDraft(feeRate = LAYER2_DEFAULT_FEE_RATE)
        else ->
            unsupportedLayer2Draft(parsed.rawInput)
    }
}

internal fun layer2RecipientValidationError(
    parsed: ParsedSendRecipient,
    provider: Layer2Provider? = null,
    connectionType: LightningNodeConnectionType? = null,
    context: Context? = null,
): String? {
    fun s(id: Int, fallback: String): String = context?.getString(id) ?: fallback
    return when (parsed) {
        is ParsedSendRecipient.Empty -> null
        is ParsedSendRecipient.Bitcoin ->
            when (provider) {
                Layer2Provider.SPARK, Layer2Provider.ARK ->
                    if (SilentPayment.isSilentPaymentAddress(parsed.address)) {
                        s(R.string.l2_error_silent_payments, "Silent payments are not supported here")
                    } else {
                        null
                    }
                else ->
                    s(
                        R.string.l2_error_bitcoin_not_on_liquid,
                        "Bitcoin addresses are not supported on Liquid send",
                    )
            }
        is ParsedSendRecipient.Liquid ->
            if (provider != null && provider != Layer2Provider.LIQUID) {
                s(R.string.l2_error_liquid_not_supported, "Liquid requests are not supported here")
            } else if (!BitcoinUtils.isLiquidMainnetAddress(parsed.address)) {
                s(R.string.l2_error_liquid_mainnet_only, "Only Liquid mainnet is supported.")
            } else {
                null
            }
        is ParsedSendRecipient.Spark ->
            if (provider == null || provider == Layer2Provider.SPARK) {
                null
            } else {
                s(R.string.l2_error_spark_not_supported, "Spark requests are not supported here")
            }
        is ParsedSendRecipient.Ark ->
            if (provider == null || provider == Layer2Provider.ARK) {
                null
            } else {
                s(R.string.l2_error_ark_not_supported, "Ark addresses are not supported here")
            }
        is ParsedSendRecipient.Lightning ->
            when {
                provider != Layer2Provider.SPARK &&
                    provider != Layer2Provider.ARK &&
                    parsed.kind == LightningKind.BOLT11 &&
                    parsed.amountSats == null ->
                    s(
                        R.string.l2_error_amountless_invoice,
                        "Amountless Lightning invoices are not supported",
                    )
                provider == Layer2Provider.SPARK && parsed.kind == LightningKind.BOLT12 ->
                    s(
                        R.string.l2_error_bolt12_not_on_spark,
                        "BOLT12 offers are not supported on Spark send",
                    )
                provider == Layer2Provider.LIGHTNING &&
                    parsed.kind == LightningKind.BOLT12 &&
                    !isLightningAddressPayment(parsed) &&
                    connectionType != LightningNodeConnectionType.CLN_REST ->
                    s(
                        R.string.l2_error_bolt12_requires_cln,
                        "BOLT12 offers require a CLN connection",
                    )
                else -> null
            }
        is ParsedSendRecipient.UnsupportedLightning -> parsed.errorMessage
        else ->
            when (provider) {
                Layer2Provider.LIQUID ->
                    s(R.string.l2_hint_liquid, "Enter a Liquid, BOLT 11/12, or LN Address")
                Layer2Provider.SPARK ->
                    s(R.string.l2_hint_spark, "Enter a Spark, BOLT 11, LNURL, or Bitcoin address")
                Layer2Provider.ARK ->
                    s(R.string.l2_hint_ark, "Enter a Bitcoin, Ark, BOLT 11/12, or LNURL")
                Layer2Provider.LIGHTNING ->
                    lightningNodeRecipientHint(connectionType, context)
                else ->
                    s(R.string.l2_hint_any, "Enter a Liquid, Spark, Ark, BOLT 11/12, or LN Address")
            }
    }
}

/** True when a BOLT12-classified input is actually a LUD-16 / BIP353-style `user@domain`. */
internal fun isLightningAddressPayment(parsed: ParsedSendRecipient.Lightning): Boolean {
    val input = parsed.paymentInput.trim()
    if (input.contains("://") || input.startsWith("lno", ignoreCase = true)) return false
    val parts = input.split("@", limit = 3)
    return parts.size == 2 && parts[0].isNotBlank() && parts[1].contains('.')
}

internal fun lightningNodeRecipientHint(
    connectionType: LightningNodeConnectionType?,
    context: Context? = null,
): String =
    when (connectionType) {
        LightningNodeConnectionType.CLN_REST ->
            context?.getString(R.string.l2_hint_ln_node_cln)
                ?: "Enter a BOLT11, BOLT12, LNURL, or LN Address"
        LightningNodeConnectionType.LND_REST,
        LightningNodeConnectionType.NWC,
        LightningNodeConnectionType.NONE,
        null,
        ->
            context?.getString(R.string.l2_hint_ln_node_default)
                ?: "Enter a BOLT11, LNURL, or LN Address"
    }

internal fun lightningNodeRecipientPlaceholder(
    connectionType: LightningNodeConnectionType?,
    context: Context? = null,
): String =
    when (connectionType) {
        LightningNodeConnectionType.CLN_REST ->
            context?.getString(R.string.send_placeholder_ln_bolt12)
                ?: "BOLT11 / BOLT12 / LN Address"
        LightningNodeConnectionType.LND_REST,
        LightningNodeConnectionType.NWC,
        LightningNodeConnectionType.NONE,
        null,
        ->
            context?.getString(R.string.send_placeholder_ln_default)
                ?: "BOLT11 / LN Address"
    }

private fun ParsedSendRecipient.Bitcoin.toLayer1Draft(useSats: Boolean): SendScreenDraft {
    return SendScreenDraft(
        recipientAddress = address,
        amountInput = amountSats?.let { formatSatsForDraft(it, useSats) }.orEmpty(),
        label = label.orEmpty(),
        payjoinUri = payjoinUri,
        payjoinRequired = payjoinRequired,
    )
}

private fun ParsedSendRecipient.Bitcoin.toSparkDraft(useSats: Boolean): SendScreenDraft =
    toBitcoinLayer2Draft(useSats)

/** Bare address + BIP21 amount/label for Spark and Ark Bitcoin destinations. */
private fun ParsedSendRecipient.Bitcoin.toBitcoinLayer2Draft(useSats: Boolean): SendScreenDraft {
    return SendScreenDraft(
        recipientAddress = address,
        amountInput = amountSats?.let { formatSatsForDraft(it, useSats) }.orEmpty(),
        label = label.orEmpty(),
        feeRate = LAYER2_DEFAULT_FEE_RATE,
    )
}

private fun unsupportedLayer2Draft(rawInput: String): SendScreenDraft =
    SendScreenDraft(
        recipientAddress = rawInput,
        feeRate = LAYER2_DEFAULT_FEE_RATE,
    )

private fun ParsedSendRecipient.Liquid.toLayer2Draft(useSats: Boolean): SendScreenDraft {
    return SendScreenDraft(
        recipientAddress = address,
        amountInput = amountSats?.let { formatSatsForDraft(it, useSats) }.orEmpty(),
        label = label.orEmpty(),
        feeRate = LAYER2_DEFAULT_FEE_RATE,
        assetId = assetId,
    )
}

private fun ParsedSendRecipient.Spark.toLayer2Draft(useSats: Boolean): SendScreenDraft {
    return SendScreenDraft(
        recipientAddress = paymentRequest,
        amountInput = amountSats?.let { formatSatsForDraft(it, useSats) }.orEmpty(),
        label = label.orEmpty(),
        feeRate = LAYER2_DEFAULT_FEE_RATE,
    )
}

private fun ParsedSendRecipient.Ark.toLayer2Draft(useSats: Boolean): SendScreenDraft {
    return SendScreenDraft(
        recipientAddress = address,
        amountInput = amountSats?.let { formatSatsForDraft(it, useSats) }.orEmpty(),
        label = label.orEmpty(),
        feeRate = LAYER2_DEFAULT_FEE_RATE,
    )
}

private fun ParsedSendRecipient.Lightning.toLayer2Draft(useSats: Boolean): SendScreenDraft {
    return SendScreenDraft(
        recipientAddress = paymentInput,
        amountInput = amountSats?.let { formatSatsForDraft(it, useSats) }.orEmpty(),
        feeRate = LAYER2_DEFAULT_FEE_RATE,
    )
}

private fun formatSatsForDraft(amountSats: Long, useSats: Boolean): String {
    return if (useSats) {
        amountSats.toString()
    } else {
        // Exact decimals - a Double round-trip can print 0.30000000 for some
        // amounts and drift the field by a sat when it is parsed again.
        BigDecimal.valueOf(amountSats, 8)
            .stripTrailingZeros()
            .toPlainString()
    }
}

private fun parsePayment(input: String): Payment? {
    runCatching { Payment(input) }
        .getOrNull()
        ?.let { return it }

    normalizedLightningPayload(input)?.let { normalized ->
        runCatching { Payment(normalized) }
            .getOrNull()
            ?.let { return it }
    }

    return null
}

private fun parseSilentPaymentRecipient(input: String): ParsedSendRecipient.Bitcoin? {
    if (!input.lowercase(Locale.US).startsWith("sp1")) {
        return null
    }
    return if (SilentPayment.isSilentPaymentAddress(input)) {
        ParsedSendRecipient.Bitcoin(
            rawInput = input,
            address = input.trim(),
        )
    } else {
        null
    }
}

private fun parseSilentPaymentUri(
    input: String,
    queryParams: Map<String, String>,
): ParsedSendRecipient.Bitcoin? {
    if (!input.startsWith("bitcoin:", ignoreCase = true)) {
        return null
    }
    val address = input.substringAfter(':').substringBefore('?').substringBefore('#').trim()
    if (!address.lowercase(Locale.US).startsWith("sp1") || !SilentPayment.isSilentPaymentAddress(address)) {
        return null
    }
    val pjParsed = PayjoinUriParser.parse(input)
    return ParsedSendRecipient.Bitcoin(
        rawInput = input,
        address = address,
        amountSats = pjParsed?.amountSats ?: queryParams["amount"]?.let(::parseBitcoinAmountToSats),
        label = pjParsed?.label ?: queryParams["label"]?.takeIf { it.isNotBlank() },
        message = pjParsed?.message ?: queryParams["message"]?.takeIf { it.isNotBlank() },
        payjoinUri = pjParsed?.takeIf { it.hasPayjoin }?.rawUri,
        payjoinRequired = pjParsed?.payjoinRequired == true,
    )
}

private fun isValidBitcoinAddress(input: String): Boolean {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return false
    return github.aeonbtc.ibiswallet.ui.screens.validateBitcoinAddress(trimmed) == null
}

private fun normalizedLightningPayload(input: String): String? {
    val prefix = "lightning:"
    return if (input.length > prefix.length && input.take(prefix.length).equals(prefix, ignoreCase = true)) {
        input.substring(prefix.length).trim()
    } else {
        null
    }
}

private fun normalizedBip353Address(input: String): String? {
    val trimmed = input.trim().removePrefix("₿")
    if (trimmed.isBlank() || trimmed.contains("://") || trimmed.contains(":")) {
        return null
    }
    val parts = trimmed.split("@", limit = 3)
    return if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
        trimmed
    } else {
        null
    }
}

private fun parseOpaqueBitcoinRecipient(
    input: String,
    queryParams: Map<String, String>,
): ParsedSendRecipient.Bitcoin? {
    if (!input.startsWith("bitcoin:", ignoreCase = true)) {
        return null
    }

    val address = input.substringAfter(':').substringBefore('?').substringBefore('#').trim()
    if (!isRecognizedBitcoinAddress(address)) {
        return null
    }
    BitcoinUtils.unsupportedNonMainnetReason(address)?.let {
        return null
    }
    val pjParsed = PayjoinUriParser.parse(input)

    return ParsedSendRecipient.Bitcoin(
        rawInput = input,
        address = address,
        amountSats = pjParsed?.amountSats ?: queryParams["amount"]?.let(::parseBitcoinAmountToSats),
        label = pjParsed?.label ?: queryParams["label"]?.takeIf { it.isNotBlank() },
        message = pjParsed?.message ?: queryParams["message"]?.takeIf { it.isNotBlank() },
        payjoinUri = pjParsed?.takeIf { it.hasPayjoin }?.rawUri,
        payjoinRequired = pjParsed?.payjoinRequired == true,
    )
}

private fun isRecognizedBitcoinAddress(address: String): Boolean {
    if (isValidBitcoinAddress(address)) {
        return true
    }
    return parsePayment(address)?.kind() == PaymentKind.BITCOIN_ADDRESS
}

private fun parseUriQueryParameters(input: String, context: Context? = null): Map<String, String> {
    val queryIndex = input.indexOf('?')
    if (queryIndex == -1 || queryIndex == input.lastIndex) {
        return emptyMap()
    }

    val params = mutableMapOf<String, String>()
    input.substring(queryIndex + 1)
        .split("&")
        .forEach { entry ->
            if (entry.isBlank()) return@forEach
            val keyValue = entry.split("=", limit = 2)
            val key = keyValue[0].lowercase(Locale.US)
            require(key.isNotBlank()) {
                context?.getString(R.string.send_err_uri_blank_key)
                    ?: "Payment URI has a blank query key"
            }
            require(!params.containsKey(key)) {
                context?.getString(R.string.send_err_uri_duplicate_key_format, key)
                    ?: "Payment URI contains duplicate '$key' parameter"
            }
            val value = keyValue.getOrElse(1) { "" }
            params[key] =
                try {
                    URLDecoder.decode(value, "UTF-8")
                } catch (e: IllegalArgumentException) {
                    throw IllegalArgumentException(
                        context?.getString(R.string.send_err_uri_percent_encoding)
                            ?: "Payment URI contains invalid percent encoding",
                        e,
                    )
                }
        }
    return params
}

private fun parseOpaqueLiquidRecipient(
    input: String,
    queryParams: Map<String, String>,
): ParsedSendRecipient.Liquid? {
    if (!input.startsWith("liquid:", ignoreCase = true) &&
        !input.startsWith("liquidnetwork:", ignoreCase = true)
    ) {
        return null
    }

    val address = input.substringAfter(':').substringBefore('?').trim()
    if (address.isBlank()) {
        return null
    }
    if (!BitcoinUtils.isLiquidMainnetAddress(address)) {
        return null
    }

    return ParsedSendRecipient.Liquid(
        rawInput = input,
        address = address,
        amountSats = queryParams["amount"]?.let(::parseLiquidAmountToSats),
        label = queryParams["label"]?.takeIf { it.isNotBlank() },
        message = queryParams["message"]?.takeIf { it.isNotBlank() },
        assetId = queryParams["assetid"]?.takeIf { it.isNotBlank() },
    )
}

/**
 * Builds a BIP21-style `spark:` payment URI over the static Spark address:
 * `spark:<address>[?amount=<btc>[&label=<enc>]]`.
 *
 * A plain amount/label request stays on the reusable static address (readable
 * amount, interoperable with wallets that only know Spark addresses). Only
 * token receives need an SDK Spark invoice (the token id has no URI field).
 * Returns the bare address when neither amount nor label is set, null on
 * blank input. Never throws.
 */
fun buildSparkAddressRequest(
    address: String?,
    amountSats: Long?,
    label: String?,
): String? {
    val bare =
        address?.trim()?.takeIf { it.isNotBlank() }?.let(::stripSparkPaymentRequest)
            ?.takeIf { it.isNotBlank() } ?: return null
    if ((amountSats == null || amountSats <= 0L) && label == null) return bare

    val params = mutableListOf<String>()
    if (amountSats != null && amountSats > 0L) {
        val btcAmount = amountSats.toDouble() / 100_000_000.0
        // Trimmed (not %.8f-padded) to match pasted-address formatting.
        val formatted = String.format(Locale.US, "%.8f", btcAmount).trimEnd('0').trimEnd('.')
        params += "amount=$formatted"
    }
    label?.let {
        params += "label=${URLEncoder.encode(it, "UTF-8")}"
    }
    if (params.isEmpty()) return bare
    return "spark:$bare?${params.joinToString("&")}"
}

/**
 * Strips a `spark:` scheme and any `?...` query params down to the bare
 * payment string the Breez SDK parses (static `spark1…` address or
 * `sparkinvoice…`). Bare inputs pass through unchanged. Never throws.
 */
fun stripSparkPaymentRequest(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return trimmed
    val lower = trimmed.lowercase(Locale.US)
    val afterScheme =
        if (lower.startsWith("spark:")) {
            trimmed.substringAfter(':')
        } else {
            trimmed
        }
    return afterScheme.substringBefore('?').trim().takeIf { it.isNotBlank() } ?: trimmed
}

private fun parseSparkRecipient(
    input: String,
    queryParams: Map<String, String>,
): ParsedSendRecipient.Spark? {
    val lower = input.lowercase(Locale.US)
    val looksLikeSpark =
        lower.startsWith("spark1") ||
            lower.startsWith("spark:") ||
            lower.startsWith("sparkinvoice")
    if (!looksLikeSpark) return null

    return ParsedSendRecipient.Spark(
        rawInput = input,
        paymentRequest = input,
        amountSats = queryParams["amount"]?.let(::parseBitcoinAmountToSats),
        label = queryParams["label"]?.takeIf { it.isNotBlank() },
    )
}

private fun parseLiquidAmountToSats(amountText: String): Long? {
    if (amountText.length > 32) return null
    return runCatching {
        BigDecimal(amountText)
            .takeIf { it.signum() >= 0 }
            ?.movePointRight(8)
            ?.longValueExact()
    }.getOrNull()
}

private fun parseBitcoinAmountToSats(amountText: String): Long? =
    parseLiquidAmountToSats(amountText)

private fun msatsToRoundedSats(amountMsats: ULong): Long? {
    if (amountMsats > Long.MAX_VALUE.toULong()) return null
    val value = amountMsats.toLong()
    return (value + 999L) / 1000L
}

/** ULong → Long without silent wraparound; absurd values yield null. */
private fun ULong?.toLongFitting(): Long? =
    this?.takeIf { it <= Long.MAX_VALUE.toULong() }?.toLong()

/** Fixed msat amount encoded in a BOLT12 offer (`lno…`), decoded via lightning-kmp. */
private fun extractBolt12OfferAmountSats(offer: String): Long? =
    runCatching {
        val cleaned =
            offer
                .trim()
                .removePrefix("lightning:")
                .removePrefix("LIGHTNING:")
                .trim()
        OfferTypes.Offer.decode(cleaned).get().amount?.let { msats ->
            msatsToRoundedSats(msats.toLong().toULong())
        }
    }.getOrNull()

private fun normalizePaymentUriInput(input: String): String {
    val schemes = listOf("bitcoin", "lightning", "liquidnetwork", "liquid")
    val scheme = schemes.firstOrNull { input.startsWith("$it://", ignoreCase = true) } ?: return input
    return input.replaceRange(scheme.length + 1, scheme.length + 3, "")
}
