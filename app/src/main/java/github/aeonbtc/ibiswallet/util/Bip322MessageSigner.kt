package github.aeonbtc.ibiswallet.util

import github.aeonbtc.ibiswallet.data.model.AddressType
import org.bitcoinj.base.AddressParser
import org.bitcoinj.base.BitcoinNetwork
import org.bitcoinj.base.Coin
import org.bitcoinj.base.LegacyAddress
import org.bitcoinj.base.ScriptType
import org.bitcoinj.base.SegwitAddress
import org.bitcoinj.base.Sha256Hash
import org.bitcoinj.core.Transaction
import org.bitcoinj.core.TransactionInput
import org.bitcoinj.core.TransactionOutPoint
import org.bitcoinj.core.TransactionWitness
import org.bitcoinj.crypto.ECKey
import org.bitcoinj.script.Script
import org.bitcoinj.script.ScriptBuilder
import java.math.BigInteger
import java.nio.ByteBuffer
import java.util.Base64

/**
 * BIP322 generic message signing and verification.
 *
 * Scope: P2PKH, P2WPKH, P2SH-P2WPKH and P2TR key-path proofs.
 *  - `smp` (simple) is produced for P2WPKH and P2TR, where a witness stack
 *    fully describes the spend.
 *  - `ful` (full) is produced for P2PKH and P2SH-P2WPKH, where the scriptSig
 *    must travel with the proof.
 *  - Verification accepts `smp`, `ful`, an unprefixed simple proof, and falls
 *    back to the BIP322 `legacy` special case (a BIP137 compact signature,
 *    verify-only in this app).
 *
 * P2WSH, arbitrary P2SH and `pof` (proof of funds) are out of scope and fail
 * closed with a clear result rather than a silent false.
 */
object Bip322MessageSigner {
    const val SIMPLE_PREFIX = "smp"
    const val FULL_PREFIX = "ful"

    private const val MESSAGE_TAG = "BIP0322-signed-message"
    private const val OP_RETURN_BYTE = 0x6A

    private val addressParser = AddressParser.getDefault(BitcoinNetwork.MAINNET)

    /** Variant reported by [verifyDetailed], for UI messaging. */
    enum class Variant { SIMPLE, FULL, LEGACY }

    data class VerifyOutcome(
        val valid: Boolean,
        val variant: Variant? = null,
    )

    /**
     * The scriptPubKey being proven. Parsed from the address itself so a
     * round-trip can never disagree with the wallet's own address rendering.
     */
    fun challengeScript(address: String): ByteArray {
        val parsed = addressParser.parseAddress(address.trim())
        return ScriptBuilder.createOutputScript(parsed).program()
    }

    /**
     * Address the given private key controls for [addressType]. Used by the
     * message-signing scan to match an address to a derived key, including
     * Taproot (BIP86 tweak) and nested SegWit, which BIP137 cannot express.
     */
    fun addressForPrivateKey(
        privateKeyBytes: ByteArray,
        addressType: AddressType,
        compressed: Boolean = true,
    ): String {
        val key = ECKey.fromPrivate(BigInteger(1, privateKeyBytes), compressed)
        return when (addressType) {
            AddressType.LEGACY -> key.toAddress(ScriptType.P2PKH, BitcoinNetwork.MAINNET).toString()
            AddressType.SEGWIT -> key.toAddress(ScriptType.P2WPKH, BitcoinNetwork.MAINNET).toString()
            AddressType.TAPROOT -> {
                val outputPub = SilentPayment.compressedPublicKey(
                    SilentPayment.deriveTaprootOutputPrivateKey(privateKeyBytes),
                )
                SegwitAddress.fromProgram(
                    BitcoinNetwork.MAINNET,
                    1,
                    outputPub.copyOfRange(1, 33),
                ).toString()
            }
            AddressType.NESTED_SEGWIT -> {
                val redeem = p2wpkhScript(pubKeyHash160(key.pubKey))
                val scriptHash = ScriptBuilder.createP2SHOutputScript(Script.parse(redeem)).chunks()[1].data
                LegacyAddress.fromScriptHash(BitcoinNetwork.MAINNET, scriptHash).toString()
            }
        }
    }

    fun sign(
        privateKeyBytes: ByteArray,
        addressType: AddressType,
        address: String,
        message: String,
        compressed: Boolean = true,
    ): String {
        require(privateKeyBytes.size == 32) { "Private key must be 32 bytes" }
        val script = challengeScript(address)
        val key = ECKey.fromPrivate(BigInteger(1, privateKeyBytes), compressed)
        return when (addressType) {
            AddressType.SEGWIT -> signSimple(key, script, addressType, message)
            AddressType.TAPROOT -> signSimple(key, script, addressType, message)
            AddressType.NESTED_SEGWIT -> signFull(key, script, addressType, message)
            AddressType.LEGACY -> signFull(key, script, addressType, message)
        }
    }

    fun verify(
        address: String,
        message: String,
        proof: String,
    ): Boolean = verifyDetailed(address, message, proof).valid

    fun verifyDetailed(
        address: String,
        message: String,
        proof: String,
    ): VerifyOutcome {
        val trimmed = proof.trim()
        if (trimmed.isEmpty()) return VerifyOutcome(false)
        return runCatching {
            val script = challengeScript(address)
            val addressType = BitcoinUtils.detectAddressType(address)
                ?: return@runCatching VerifyOutcome(false)
            when {
                trimmed.startsWith(FULL_PREFIX) -> {
                    val tx = decodeTransaction(trimmed.removePrefix(FULL_PREFIX))
                    val toSpend = toSpend(message, script)
                    if (!isExpectedToSign(tx, toSpend.getTxId())) {
                        VerifyOutcome(false)
                    } else {
                        VerifyOutcome(
                            valid = verifyToSign(tx, addressType, script),
                            variant = Variant.FULL,
                        )
                    }
                }
                trimmed.startsWith(SIMPLE_PREFIX) -> {
                    val witness = decodeWitness(trimmed.removePrefix(SIMPLE_PREFIX))
                        ?: return@runCatching VerifyOutcome(false)
                    val scenario = simpleToSign(message, script, witness)
                    if (!isExpectedToSign(scenario.tx, scenario.toSpendTxId)) {
                        VerifyOutcome(false)
                    } else {
                        VerifyOutcome(
                            valid = verifyToSign(scenario.tx, addressType, script),
                            variant = Variant.SIMPLE,
                        )
                    }
                }
                else -> {
                    // Backward compatibility: an unprefixed proof is assumed
                    // to be the simple variant, with BIP137 as the legacy
                    // fallback (the spec's legacy special case is BIP137).
                    val witness = decodeWitness(trimmed)
                    val simpleValid =
                        if (witness != null) {
                            val scenario = simpleToSign(message, script, witness)
                            isExpectedToSign(scenario.tx, scenario.toSpendTxId) &&
                                verifyToSign(scenario.tx, addressType, script)
                        } else {
                            false
                        }
                    when {
                        simpleValid -> VerifyOutcome(true, Variant.SIMPLE)
                        LegacyMessageVerifier.verify(address, message, trimmed) ->
                            VerifyOutcome(true, Variant.LEGACY)
                        else -> VerifyOutcome(false)
                    }
                }
            }
        }.getOrDefault(VerifyOutcome(false))
    }

    // ==================== Signing ====================

    private fun signSimple(
        key: ECKey,
        challenge: ByteArray,
        addressType: AddressType,
        message: String,
    ): String {
        val toSpend = toSpend(message, challenge)
        val toSign = toSign(toSpend.getTxId(), null, null)
        val witness =
            when (addressType) {
                AddressType.TAPROOT -> {
                    val digest = taprootDigest(toSign, toSpend.getTxId(), challenge)
                    val tweaked = SilentPayment.deriveTaprootOutputPrivateKey(key.privKeyBytes)
                    val signature = SilentPayment.schnorrSign(tweaked, digest)
                    check(SilentPayment.schnorrVerify(challenge.copyOfRange(2, 34), digest, signature)) {
                        "BIP322 taproot self-verification failed"
                    }
                    TransactionWitness.of(listOf(signature))
                }
                AddressType.SEGWIT -> witnessP2wpkh(toSign, key)
                else -> throw IllegalArgumentException("Simple proofs support P2WPKH and P2TR only")
            }
        return SIMPLE_PREFIX + Base64.getEncoder().encodeToString(witness.serialize())
    }

    private fun signFull(
        key: ECKey,
        challenge: ByteArray,
        addressType: AddressType,
        message: String,
    ): String {
        val toSpend = toSpend(message, challenge)
        val signature =
            when (addressType) {
                AddressType.LEGACY -> {
                    val unsigned = toSign(toSpend.getTxId(), null, null)
                    val digest = unsigned.hashForSignature(
                        0,
                        Script.parse(challenge),
                        Transaction.SigHash.ALL,
                        false,
                    )
                    derSignature(key, digest)
                }
                AddressType.NESTED_SEGWIT -> {
                    val unsigned = toSign(toSpend.getTxId(), null, null)
                    val digest = unsigned.hashForWitnessSignature(
                        0,
                        p2pkhScriptCode(key.pubKey),
                        Coin.ZERO,
                        Transaction.SigHash.ALL,
                        false,
                    )
                    derSignature(key, digest)
                }
                else -> throw IllegalArgumentException("Full proofs support P2PKH and P2SH-P2WPKH only")
            }
        val scriptSig =
            if (addressType == AddressType.NESTED_SEGWIT) {
                // P2SH-P2WPKH: scriptSig pushes the redeem script, the
                // signature and pubkey travel in the witness.
                val redeem = p2wpkhScript(pubKeyHash160(key.pubKey))
                Script.parse(Script.createInputScript(redeem))
            } else {
                Script.parse(Script.createInputScript(signature, key.pubKey))
            }
        val networkWitness =
            if (addressType == AddressType.NESTED_SEGWIT) {
                TransactionWitness.of(listOf(signature, key.pubKey))
            } else {
                null
            }
        val signed = toSign(toSpend.getTxId(), networkWitness, scriptSig)
        check(verifyToSign(signed, addressType, challenge)) {
            "BIP322 full self-verification failed"
        }
        return FULL_PREFIX + Base64.getEncoder().encodeToString(signed.serialize())
    }

    private fun witnessP2wpkh(
        toSign: Transaction,
        key: ECKey,
    ): TransactionWitness {
        val digest = toSign.hashForWitnessSignature(
            0,
            p2pkhScriptCode(key.pubKey),
            Coin.ZERO,
            Transaction.SigHash.ALL,
            false,
        )
        return TransactionWitness.of(listOf(derSignature(key, digest), key.pubKey))
    }

    private fun derSignature(
        key: ECKey,
        digest: Sha256Hash,
    ): ByteArray = key.sign(digest).encodeToDER() + byteArrayOf(Transaction.SigHash.ALL.byteValue())

    // ==================== Verification ====================

    private fun verifyToSign(
        tx: Transaction,
        addressType: AddressType,
        challenge: ByteArray,
    ): Boolean {
        if (tx.getInputs().size != 1) return false
        val input = tx.getInputs().first()
        if (tx.getVersion() != 0L || tx.lockTime().rawValue() != 0L) return false
        val sequence = input.getSequenceNumber()
        if (sequence != 0L) return false
        val witness = input.witness
        val scriptSig = input.getScriptBytes()

        return when (addressType) {
            AddressType.LEGACY -> verifyP2pkh(tx, challenge)
            AddressType.SEGWIT -> verifyP2wpkh(tx, challenge, witness, scriptSig)
            AddressType.NESTED_SEGWIT -> verifyNested(tx, challenge, witness, scriptSig)
            AddressType.TAPROOT -> verifyTaproot(tx, challenge, witness)
        }
    }

    private fun verifyP2pkh(
        tx: Transaction,
        challenge: ByteArray,
    ): Boolean {
        val chunks = runCatching { Script.parse(tx.getInputs().first().getScriptBytes()).chunks() }.getOrNull()
            ?: return false
        if (chunks.size < 2) return false
        val signature = chunks[0].data
        val pubKey = chunks[1].data
        if (signature == null || pubKey == null || signature.size < 2) return false
        val hash = pubKeyHash160(pubKey)
        if (!challenge.contentEquals(p2pkhScript(hash))) return false
        val digest = tx.hashForSignature(
            0,
            Script.parse(challenge),
            Transaction.SigHash.ALL,
            false,
        )
        return verifyEcdsa(digest, signature, pubKey)
    }

    private fun verifyP2wpkh(
        tx: Transaction,
        challenge: ByteArray,
        witness: TransactionWitness?,
        scriptSig: ByteArray,
    ): Boolean {
        if (scriptSig.isNotEmpty()) return false
        return verifyWitnessP2wpkh(tx, challenge, witness)
    }

    private fun verifyNested(
        tx: Transaction,
        challenge: ByteArray,
        witness: TransactionWitness?,
        scriptSig: ByteArray,
    ): Boolean {
        val redeem = if (scriptSig.isEmpty()) {
            // Simple proofs carry only the witness. Reconstruct the P2SH
            // redeem script from the witness pubkey so spec-correct `smp`
            // proofs for nested SegWit still verify.
            val pubKey = witness?.let { if (it.pushCount == 2) it.getPush(1) else null } ?: return false
            p2wpkhScript(pubKeyHash160(pubKey))
        } else {
            val chunks = runCatching { Script.parse(scriptSig).chunks() }.getOrNull() ?: return false
            if (chunks.size != 1) return false
            chunks[0].data ?: return false
        }
        if (!challenge.contentEquals(ScriptBuilder.createP2SHOutputScript(Script.parse(redeem)).program())) return false
        if (redeem.size != 22 || redeem[0] != 0x00.toByte() || redeem[1] != 0x14.toByte()) return false
        return verifyWitnessP2wpkh(tx, p2wpkhScript(redeem.copyOfRange(2, 22)), witness)
    }

    private fun verifyWitnessP2wpkh(
        tx: Transaction,
        expectedChallenge: ByteArray,
        witness: TransactionWitness?,
    ): Boolean {
        if (witness == null || witness.pushCount != 2) return false
        val signature = witness.getPush(0)
        val pubKey = witness.getPush(1)
        if (signature.size < 2 || pubKey.size != 33) return false
        val hash = pubKeyHash160(pubKey)
        if (!expectedChallenge.contentEquals(p2wpkhScript(hash))) return false
        val digest = tx.hashForWitnessSignature(
            0,
            p2pkhScriptCode(pubKey),
            Coin.ZERO,
            Transaction.SigHash.ALL,
            false,
        )
        return verifyEcdsa(digest, signature, pubKey)
    }

    private fun verifyTaproot(
        tx: Transaction,
        challenge: ByteArray,
        witness: TransactionWitness?,
    ): Boolean {
        if (challenge.size != 34 || challenge[0] != 0x51.toByte() || challenge[1] != 0x20.toByte()) return false
        if (witness == null || witness.pushCount != 1) return false
        val signature = witness.getPush(0)
        if (signature.size != 64) return false
        val outputKey = challenge.copyOfRange(2, 34)
        val toSpendTxId = tx.getInputs().first().outpoint.hash()
        val digest = taprootDigest(tx, toSpendTxId, challenge)
        return SilentPayment.schnorrVerify(outputKey, digest, signature)
    }

    private fun taprootDigest(
        tx: Transaction,
        toSpendTxId: Sha256Hash,
        challenge: ByteArray,
    ): ByteArray {
        val input = tx.getInputs().first()
        return SilentPayment.taprootKeySpendSighash(
            version = tx.getVersion().toInt(),
            lockTime = tx.lockTime().rawValue().toUInt(),
            inputs = listOf(
                SilentPayment.SighashTxIn(
                    txidHex = toSpendTxId.toString(),
                    vout = input.outpoint.index().toUInt(),
                    sequence = input.getSequenceNumber().toUInt(),
                    prevScriptPubKey = challenge,
                    prevValueSats = 0uL,
                ),
            ),
            outputs = tx.getOutputs().map { output ->
                SilentPayment.SighashTxOut(
                    valueSats = output.value.value.toULong(),
                    scriptPubKey = output.scriptBytes,
                )
            },
            inputIndex = 0,
        )
    }

    private fun verifyEcdsa(
        digest: Sha256Hash,
        signatureWithType: ByteArray,
        pubKey: ByteArray,
    ): Boolean =
        runCatching {
            if (signatureWithType.size < 2) return false
            require(signatureWithType.last() == Transaction.SigHash.ALL.byteValue())
            val der = signatureWithType.copyOf(signatureWithType.size - 1)
            val signature = ECKey.ECDSASignature.decodeFromDER(der)
            ECKey.fromPublicOnly(pubKey).verify(digest, signature)
        }.getOrDefault(false)

    // ==================== Transaction construction ====================

    private fun toSpend(
        message: String,
        challenge: ByteArray,
    ): Transaction {
        val messageHash = SilentPayment.taggedHash(MESSAGE_TAG, message.toByteArray(Charsets.UTF_8))
        val tx = Transaction()
        tx.setVersion(0)
        tx.setLockTime(0L)
        // OP_0 PUSH32[message_hash]
        val scriptSig = byteArrayOf(0x00, 0x20) + messageHash
        val outpoint = TransactionOutPoint(0xFFFFFFFFL, Sha256Hash.ZERO_HASH)
        tx.addInput(
            TransactionInput(tx, scriptSig, outpoint, 0L, null, TransactionWitness.EMPTY),
        )
        tx.addOutput(Coin.ZERO, Script.parse(challenge))
        return tx
    }

    private fun toSign(
        toSpendTxId: Sha256Hash,
        witness: TransactionWitness?,
        scriptSig: Script?,
    ): Transaction {
        val tx = Transaction()
        tx.setVersion(0)
        tx.setLockTime(0L)
        val outpoint = TransactionOutPoint(0L, toSpendTxId)
        tx.addInput(
            TransactionInput(
                tx,
                scriptSig?.program() ?: ByteArray(0),
                outpoint,
                0L,
                null,
                witness ?: TransactionWitness.EMPTY,
            ),
        )
        tx.addOutput(Coin.ZERO, Script.parse(byteArrayOf(OP_RETURN_BYTE.toByte())))
        return tx
    }

    private data class SimpleScenario(
        val tx: Transaction,
        val toSpendTxId: Sha256Hash,
    )

    private fun simpleToSign(
        message: String,
        challenge: ByteArray,
        witness: TransactionWitness,
    ): SimpleScenario {
        val toSpend = toSpend(message, challenge)
        val tx = toSign(toSpend.getTxId(), witness, null)
        return SimpleScenario(tx, toSpend.getTxId())
    }

    private fun isExpectedToSign(
        tx: Transaction,
        toSpendTxId: Sha256Hash,
    ): Boolean {
        if (tx.getInputs().size != 1) return false
        val outpoint = tx.getInputs().first().outpoint
        if (outpoint.hash() != toSpendTxId || outpoint.index() != 0L) return false
        val outputs = tx.getOutputs()
        if (outputs.size != 1) return false
        val output = outputs.first()
        return output.value.value == 0L &&
            output.scriptBytes.contentEquals(byteArrayOf(OP_RETURN_BYTE.toByte()))
    }

    private fun decodeWitness(base64: String): TransactionWitness? =
        runCatching {
            val bytes = Base64.getDecoder().decode(base64.trim())
            TransactionWitness.read(ByteBuffer.wrap(bytes))
        }.getOrNull()

    private fun decodeTransaction(base64: String): Transaction =
        Transaction.read(ByteBuffer.wrap(Base64.getDecoder().decode(base64.trim())))

    // ==================== Script helpers ====================

    private fun p2pkhScriptCode(pubKey: ByteArray): ByteArray = p2pkhScript(pubKeyHash160(pubKey))

    private fun pubKeyHash160(pubKey: ByteArray): ByteArray = ECKey.fromPublicOnly(pubKey).pubKeyHash

    private fun p2pkhScript(pubKeyHash: ByteArray): ByteArray =
        byteArrayOf(0x76, 0xa9.toByte(), 0x14) + pubKeyHash + byteArrayOf(0x88.toByte(), 0xac.toByte())

    private fun p2wpkhScript(pubKeyHash: ByteArray): ByteArray =
        byteArrayOf(0x00, 0x14) + pubKeyHash
}
