package github.aeonbtc.ibiswallet.data.local

import github.aeonbtc.ibiswallet.util.InputLimits
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

/**
 * Per-wallet store for the presigned emergency-exit plan
 * (bark `Wallet.presignEmergencyExit`).
 *
 * Plain app-private files, not SecureStorage: a plan is signed transaction data
 * that only pays the wallet's own revealed change addresses, so it is not key
 * material, and it is worth keeping without rewriting the whole encrypted prefs
 * file. It is still wiped with the wallet (delete / full wipe / duress disable).
 *
 * Writes go to `<id>.json.tmp` and rename over the live file, so a process kill
 * mid-write can never truncate the plan that was already there.
 */
object ArkExitPlanStorage {
    private const val ROOT = "ark-exit-plans"
    private const val FORMAT = "ibis-ark-presigned-exit"
    const val VERSION = 1

    fun root(filesDir: File): File = File(filesDir, ROOT)

    private fun planFile(filesDir: File, walletId: String): File =
        File(root(filesDir), "${sanitize(walletId)}.json")

    /** Returns false when the plan could not be written - callers fail open. */
    fun write(filesDir: File, walletId: String, json: String): Boolean {
        if (walletId.isBlank() || json.isBlank()) return false
        val dir = root(filesDir)
        if (!dir.isDirectory && !dir.mkdirs()) return false
        val target = planFile(filesDir, walletId)
        val tmp = File(dir, "${sanitize(walletId)}.json.tmp")
        return runCatching {
            FileOutputStream(tmp).use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            // renameTo does not replace on every filesystem - drop the old file first.
            if (!tmp.renameTo(target)) {
                target.delete()
                check(tmp.renameTo(target))
            }
            true
        }.getOrElse {
            tmp.delete()
            false
        }
    }

    /** Stored plan JSON, or null when missing, oversized, or not a valid plan. */
    fun read(filesDir: File, walletId: String): String? {
        if (walletId.isBlank()) return null
        val file = planFile(filesDir, walletId)
        if (!file.isFile) return null
        if (file.length() <= 0L || file.length() > InputLimits.MEDIUM_JSON_BYTES) return null
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val head = JSONObject(raw)
            if (head.optString("format") != FORMAT || head.optInt("version") != VERSION) {
                null
            } else {
                raw
            }
        }.getOrNull()
    }

    fun delete(filesDir: File, walletId: String) {
        if (walletId.isBlank()) return
        planFile(filesDir, walletId).delete()
        File(root(filesDir), "${sanitize(walletId)}.json.tmp").delete()
    }

    fun deleteAll(filesDir: File) {
        runCatching { root(filesDir).deleteRecursively() }
    }

    /** Wallet ids are UUIDs, but never trust one as a file name. */
    private fun sanitize(walletId: String): String =
        walletId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }.ifBlank { "wallet" }
}
