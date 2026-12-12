package github.aeonbtc.ibiswallet.data.payjoin

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.payjoindevkit.ForeignException
import org.payjoindevkit.JsonReceiverSessionPersister
import org.payjoindevkit.JsonSenderSessionPersister

/**
 * Per-wallet encrypted SQLite store for BIP77 Payjoin v2 session event logs,
 * UTXO reservations, and receiver anti-probing seen-input records.
 *
 * Stored at `<filesDir>/payjoin/<walletId>.db`. Event JSON strings (which may
 * contain signed Original PSBTs / fallback transactions) are encrypted at rest
 * with AES-256-GCM using a per-wallet key stored in `SecureStorage`.
 */
class PayjoinSessionStore(
    private val dbFile: File,
    private val aesKeyBytes: ByteArray,
) : AutoCloseable {
    data class StoredSessionRecord(
        val sessionId: String,
        val walletId: String,
        val role: PayjoinRole,
        val status: PayjoinSessionStatus,
        val createdAtMs: Long,
        val expiresAtMs: Long?,
        val bip21Uri: String,
        val address: String,
        val amountSats: Long?,
        val originalFeeSats: Long,
        val proposedFeeSats: Long?,
        val feeRateSatPerVb: Double,
        val label: String?,
        val payjoinRequired: Boolean,
        val originalTxid: String?,
        val finalTxid: String?,
        val originalPsbtBase64: String?,
        val proposalPsbtBase64: String?,
        val reservedOutpoints: Set<String>,
        val receiverPubkeyHex: String?,
        val ohttpRelay: String?,
        val errorMessage: String?,
        val isClosed: Boolean,
    )

    private val lock = Any()
    private val random = SecureRandom()
    private var database: SQLiteDatabase? = null

    private fun openDbLocked(): SQLiteDatabase {
        database?.takeIf { it.isOpen }?.let { return it }
        dbFile.parentFile?.mkdirs()
        return SQLiteDatabase.openOrCreateDatabase(dbFile, null).also { db ->
            db.execSQL("PRAGMA foreign_keys = ON")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS payjoin_sessions (
                    session_id TEXT PRIMARY KEY,
                    wallet_id TEXT NOT NULL,
                    role TEXT NOT NULL,
                    status TEXT NOT NULL,
                    created_at_ms INTEGER NOT NULL,
                    expires_at_ms INTEGER,
                    bip21_uri_enc BLOB NOT NULL,
                    address TEXT NOT NULL,
                    amount_sats INTEGER,
                    original_fee_sats INTEGER NOT NULL DEFAULT 0,
                    proposed_fee_sats INTEGER,
                    fee_rate REAL NOT NULL DEFAULT 1.0,
                    label_enc BLOB,
                    payjoin_required INTEGER NOT NULL DEFAULT 0,
                    original_txid TEXT,
                    final_txid TEXT,
                    original_psbt_enc BLOB,
                    proposal_psbt_enc BLOB,
                    reserved_outpoints_json TEXT NOT NULL DEFAULT '[]',
                    receiver_pubkey_hex TEXT,
                    ohttp_relay TEXT,
                    error_message TEXT,
                    is_closed INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS payjoin_session_events (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    session_id TEXT NOT NULL,
                    ciphertext BLOB NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS idx_payjoin_events_session ON payjoin_session_events(session_id, id)",
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS payjoin_seen_inputs (
                    outpoint TEXT PRIMARY KEY,
                    seen_at_ms INTEGER NOT NULL,
                    session_id TEXT
                )
                """.trimIndent(),
            )
            ensureColumnLocked(db, "payjoin_sessions", "original_psbt_enc", "BLOB")
            ensureColumnLocked(db, "payjoin_seen_inputs", "session_id", "TEXT")
            database = db
        }
    }

    private fun ensureColumnLocked(
        db: SQLiteDatabase,
        table: String,
        column: String,
        definition: String,
    ) {
        val exists =
            db.rawQuery("PRAGMA table_info($table)", emptyArray()).use { cursor ->
                val nameIdx = cursor.getColumnIndex("name")
                var found = false
                while (cursor.moveToNext()) {
                    if (nameIdx >= 0 && cursor.getString(nameIdx).equals(column, ignoreCase = true)) {
                        found = true
                        break
                    }
                }
                found
            }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    fun upsertSession(record: StoredSessionRecord) {
        synchronized(lock) {
            val db = openDbLocked()
            val values =
                ContentValues().apply {
                    put("session_id", record.sessionId)
                    put("wallet_id", record.walletId)
                    put("role", record.role.name)
                    put("status", record.status.name)
                    put("created_at_ms", record.createdAtMs)
                    if (record.expiresAtMs != null) put("expires_at_ms", record.expiresAtMs) else putNull("expires_at_ms")
                    put("bip21_uri_enc", encryptText(record.bip21Uri))
                    put("address", record.address)
                    if (record.amountSats != null) put("amount_sats", record.amountSats) else putNull("amount_sats")
                    put("original_fee_sats", record.originalFeeSats)
                    if (record.proposedFeeSats != null) put("proposed_fee_sats", record.proposedFeeSats) else putNull("proposed_fee_sats")
                    put("fee_rate", record.feeRateSatPerVb)
                    if (record.label != null) put("label_enc", encryptText(record.label)) else putNull("label_enc")
                    put("payjoin_required", if (record.payjoinRequired) 1 else 0)
                    put("original_txid", record.originalTxid)
                    put("final_txid", record.finalTxid)
                    if (record.originalPsbtBase64 != null) {
                        put("original_psbt_enc", encryptText(record.originalPsbtBase64))
                    } else {
                        putNull("original_psbt_enc")
                    }
                    if (record.proposalPsbtBase64 != null) {
                        put("proposal_psbt_enc", encryptText(record.proposalPsbtBase64))
                    } else {
                        putNull("proposal_psbt_enc")
                    }
                    put("reserved_outpoints_json", JSONArray(record.reservedOutpoints.toList()).toString())
                    put("receiver_pubkey_hex", record.receiverPubkeyHex)
                    put("ohttp_relay", record.ohttpRelay)
                    put("error_message", record.errorMessage)
                    put("is_closed", if (record.isClosed) 1 else 0)
                }
            db.insertWithOnConflict("payjoin_sessions", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    fun getSession(sessionId: String): StoredSessionRecord? =
        synchronized(lock) {
            val db = openDbLocked()
            db.rawQuery(
                "SELECT * FROM payjoin_sessions WHERE session_id = ? LIMIT 1",
                arrayOf(sessionId),
            ).use { cursor ->
                if (!cursor.moveToFirst()) return null
                readSessionCursor(cursor)
            }
        }

    fun listOpenSessions(role: PayjoinRole? = null): List<StoredSessionRecord> =
        synchronized(lock) {
            val db = openDbLocked()
            val sql =
                if (role != null) {
                    "SELECT * FROM payjoin_sessions WHERE is_closed = 0 AND role = ? ORDER BY created_at_ms DESC"
                } else {
                    "SELECT * FROM payjoin_sessions WHERE is_closed = 0 ORDER BY created_at_ms DESC"
                }
            val args = if (role != null) arrayOf(role.name) else emptyArray()
            db.rawQuery(sql, args).use { cursor ->
                val out = mutableListOf<StoredSessionRecord>()
                while (cursor.moveToNext()) {
                    readSessionCursor(cursor)?.let(out::add)
                }
                out
            }
        }

    fun findSenderSessionByReceiverPubkey(pubkeyHex: String): StoredSessionRecord? =
        synchronized(lock) {
            val db = openDbLocked()
            db.rawQuery(
                "SELECT * FROM payjoin_sessions WHERE role = ? AND receiver_pubkey_hex = ? ORDER BY is_closed ASC, created_at_ms DESC LIMIT 1",
                arrayOf(PayjoinRole.SENDER.name, pubkeyHex),
            ).use { cursor ->
                if (cursor.moveToFirst()) readSessionCursor(cursor) else null
            }
        }

    fun getAllReservedOutpoints(): Set<String> =
        synchronized(lock) {
            val db = openDbLocked()
            db.rawQuery(
                "SELECT reserved_outpoints_json, status, role, payjoin_required FROM payjoin_sessions WHERE is_closed = 0",
                emptyArray(),
            ).use { cursor ->
                val reserved = LinkedHashSet<String>()
                while (cursor.moveToNext()) {
                    val status =
                        runCatching { PayjoinSessionStatus.valueOf(cursor.getString(1)) }.getOrNull()
                    val role =
                        runCatching { PayjoinRole.valueOf(cursor.getString(2)) }.getOrNull()
                    val payjoinRequired = cursor.getInt(3) != 0
                    val keepSenderFallbackReservation =
                        role == PayjoinRole.SENDER &&
                            !payjoinRequired &&
                            (status == PayjoinSessionStatus.EXPIRED || status == PayjoinSessionStatus.FAILED)
                    if (status?.isTerminal == true && !keepSenderFallbackReservation) continue
                    val rawJson = cursor.getString(0).orEmpty()
                    parseOutpointSet(rawJson).forEach(reserved::add)
                }
                reserved
            }
        }

    /**
     * Checks whether [outpoint] was seen in an earlier receiver Payjoin attempt
     * (excluding [sessionId] itself so transient retries do not self-reject).
     */
    fun isInputSeenInOtherSession(
        outpoint: String,
        sessionId: String,
    ): Boolean =
        synchronized(lock) {
            val db = openDbLocked()
            db.rawQuery(
                "SELECT 1 FROM payjoin_seen_inputs WHERE outpoint = ? AND (session_id IS NULL OR session_id != ?) LIMIT 1",
                arrayOf(outpoint, sessionId),
            ).use { it.moveToFirst() }
        }

    fun markInputsSeen(
        outpoints: Iterable<String>,
        sessionId: String,
    ) {
        synchronized(lock) {
            val db = openDbLocked()
            val now = System.currentTimeMillis()
            for (outpoint in outpoints) {
                val values =
                    ContentValues().apply {
                        put("outpoint", outpoint)
                        put("seen_at_ms", now)
                        put("session_id", sessionId)
                    }
                db.insertWithOnConflict("payjoin_seen_inputs", null, values, SQLiteDatabase.CONFLICT_IGNORE)
            }
        }
    }

    fun senderPersister(sessionId: String): JsonSenderSessionPersister =
        object : JsonSenderSessionPersister {
            override fun save(event: String) = appendEvent(sessionId, event)

            override fun load(): List<String> = loadEvents(sessionId)

            override fun closeSession() = markPersisterClosed(sessionId)
        }

    fun receiverPersister(sessionId: String): JsonReceiverSessionPersister =
        object : JsonReceiverSessionPersister {
            override fun save(event: String) = appendEvent(sessionId, event)

            override fun load(): List<String> = loadEvents(sessionId)

            override fun closeSession() = markPersisterClosed(sessionId)
        }

    private fun appendEvent(
        sessionId: String,
        eventJson: String,
    ) {
        try {
            synchronized(lock) {
                val db = openDbLocked()
                val values =
                    ContentValues().apply {
                        put("session_id", sessionId)
                        put("ciphertext", encryptText(eventJson))
                    }
                val rowId = db.insert("payjoin_session_events", null, values)
                if (rowId == -1L) {
                    throw ForeignException.InternalException("Failed to persist Payjoin event")
                }
            }
        } catch (e: ForeignException) {
            throw e
        } catch (e: Exception) {
            throw ForeignException.InternalException(e.message ?: "Payjoin storage failure")
        }
    }

    private fun loadEvents(sessionId: String): List<String> {
        try {
            return synchronized(lock) {
                val db = openDbLocked()
                db.rawQuery(
                    "SELECT ciphertext FROM payjoin_session_events WHERE session_id = ? ORDER BY id ASC",
                    arrayOf(sessionId),
                ).use { cursor ->
                    val events = ArrayList<String>(cursor.count.coerceAtLeast(0))
                    while (cursor.moveToNext()) {
                        events.add(decryptText(cursor.getBlob(0)))
                    }
                    events
                }
            }
        } catch (e: Exception) {
            throw ForeignException.InternalException(e.message ?: "Failed to load Payjoin events")
        }
    }

    private fun markPersisterClosed(
        @Suppress("UNUSED_PARAMETER") sessionId: String,
    ) {
        // Intentional no-op on payjoin_sessions.is_closed:
        // rust-payjoin closes the sender event log as soon as a proposal PSBT arrives,
        // BEFORE Ibis validates, signs, and broadcasts the proposal (or prompts Spend Auth).
        // App-level session closure and UTXO reservation release are controlled exclusively
        // by PayjoinManager once a transaction is broadcast or the session is cancelled/dismissed.
    }

    private fun readSessionCursor(cursor: android.database.Cursor): StoredSessionRecord? =
        runCatching {
            val expiresIdx = cursor.getColumnIndexOrThrow("expires_at_ms")
            val amountIdx = cursor.getColumnIndexOrThrow("amount_sats")
            val proposedFeeIdx = cursor.getColumnIndexOrThrow("proposed_fee_sats")
            val labelIdx = cursor.getColumnIndexOrThrow("label_enc")
            val origTxidIdx = cursor.getColumnIndexOrThrow("original_txid")
            val finalTxidIdx = cursor.getColumnIndexOrThrow("final_txid")
            val origPsbtIdx = cursor.getColumnIndex("original_psbt_enc")
            val propPsbtIdx = cursor.getColumnIndexOrThrow("proposal_psbt_enc")
            val recvPkIdx = cursor.getColumnIndexOrThrow("receiver_pubkey_hex")
            val relayIdx = cursor.getColumnIndexOrThrow("ohttp_relay")
            val errIdx = cursor.getColumnIndexOrThrow("error_message")

            StoredSessionRecord(
                sessionId = cursor.getString(cursor.getColumnIndexOrThrow("session_id")),
                walletId = cursor.getString(cursor.getColumnIndexOrThrow("wallet_id")),
                role = PayjoinRole.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("role"))),
                status = PayjoinSessionStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow("status"))),
                createdAtMs = cursor.getLong(cursor.getColumnIndexOrThrow("created_at_ms")),
                expiresAtMs = if (cursor.isNull(expiresIdx)) null else cursor.getLong(expiresIdx),
                bip21Uri = decryptText(cursor.getBlob(cursor.getColumnIndexOrThrow("bip21_uri_enc"))),
                address = cursor.getString(cursor.getColumnIndexOrThrow("address")),
                amountSats = if (cursor.isNull(amountIdx)) null else cursor.getLong(amountIdx),
                originalFeeSats = cursor.getLong(cursor.getColumnIndexOrThrow("original_fee_sats")),
                proposedFeeSats = if (cursor.isNull(proposedFeeIdx)) null else cursor.getLong(proposedFeeIdx),
                feeRateSatPerVb = cursor.getDouble(cursor.getColumnIndexOrThrow("fee_rate")),
                label = if (cursor.isNull(labelIdx)) null else decryptText(cursor.getBlob(labelIdx)),
                payjoinRequired = cursor.getInt(cursor.getColumnIndexOrThrow("payjoin_required")) != 0,
                originalTxid = if (cursor.isNull(origTxidIdx)) null else cursor.getString(origTxidIdx),
                finalTxid = if (cursor.isNull(finalTxidIdx)) null else cursor.getString(finalTxidIdx),
                originalPsbtBase64 =
                    if (origPsbtIdx < 0 || cursor.isNull(origPsbtIdx)) {
                        null
                    } else {
                        decryptText(cursor.getBlob(origPsbtIdx))
                    },
                proposalPsbtBase64 = if (cursor.isNull(propPsbtIdx)) null else decryptText(cursor.getBlob(propPsbtIdx)),
                reservedOutpoints =
                    parseOutpointSet(cursor.getString(cursor.getColumnIndexOrThrow("reserved_outpoints_json"))),
                receiverPubkeyHex = if (cursor.isNull(recvPkIdx)) null else cursor.getString(recvPkIdx),
                ohttpRelay = if (cursor.isNull(relayIdx)) null else cursor.getString(relayIdx),
                errorMessage = if (cursor.isNull(errIdx)) null else cursor.getString(errIdx),
                isClosed = cursor.getInt(cursor.getColumnIndexOrThrow("is_closed")) != 0,
            )
        }.getOrNull()

    private fun parseOutpointSet(rawJson: String): Set<String> =
        runCatching {
            val arr = JSONArray(rawJson)
            val set = LinkedHashSet<String>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty()) set.add(item)
            }
            set
        }.getOrDefault(emptySet())

    private fun encryptText(plain: String): ByteArray {
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKeyBytes, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
        return iv + encrypted
    }

    private fun decryptText(blob: ByteArray): String {
        require(blob.size > 12) { "Truncated Payjoin ciphertext" }
        val iv = blob.copyOfRange(0, 12)
        val ciphertext = blob.copyOfRange(12, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKeyBytes, "AES"), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    }

    override fun close() {
        synchronized(lock) {
            runCatching { database?.close() }
            database = null
        }
    }

    companion object {
        fun dbFileForWallet(
            filesDir: File,
            walletId: String,
        ): File = File(File(filesDir, "payjoin"), "$walletId.db")
    }
}
