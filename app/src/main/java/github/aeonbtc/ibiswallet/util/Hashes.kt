package github.aeonbtc.ibiswallet.util

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Shared hash primitives.
 *
 * Several protocol helpers (BIP-352 silent payments, NIP-44, NIP-47, the Elements PSET signer,
 * Electrum seed derivation, UR accounts, Ark backup encryption) each carried a private copy of
 * one or both of these. The bodies were identical, so they live here now instead of being
 * re-implemented per file.
 */

/** SHA-256 digest of [data]. */
fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

/** Double SHA-256 (Bitcoin's `hash256`). */
fun sha256d(data: ByteArray): ByteArray = sha256(sha256(data))

/** HMAC-SHA256 of [data] keyed with [key]. */
fun hmacSha256(
    key: ByteArray,
    data: ByteArray,
): ByteArray {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(key, "HmacSHA256"))
    return mac.doFinal(data)
}
