package github.aeonbtc.ibiswallet.util

import org.bitcoinj.base.AddressParser
import org.bitcoinj.base.BitcoinNetwork
import org.bitcoinj.crypto.utils.MessageVerifyUtils
import java.security.SignatureException

/**
 * Verification-only compatibility shim for pre-BIP322 message signatures
 * (BIP137 compact signatures). BIP322 defines this as its `legacy` special
 * case, so historical proofs still verify, but Ibis never produces them -
 * signing goes through [Bip322MessageSigner].
 */
object LegacyMessageVerifier {
    private val mainnetAddressParser = AddressParser.getDefault(BitcoinNetwork.MAINNET)

    fun verify(
        address: String,
        message: String,
        signatureBase64: String,
    ): Boolean =
        try {
            val parsedAddress = mainnetAddressParser.parseAddress(address.trim())
            MessageVerifyUtils.verifyMessage(parsedAddress, message, signatureBase64.trim())
            true
        } catch (_: SignatureException) {
            false
        } catch (_: Exception) {
            false
        }
}
