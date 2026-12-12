package github.aeonbtc.ibiswallet.data.repository

import uniffi.bark.RecoveryBucket
import uniffi.bark.RecoveryReport

/**
 * Seed-mailbox recovery policy for Bark sessions.
 *
 * Bark 0.9+ runs `start_recovery()` only on the [Wallet.open] that **creates** the
 * local DB (`skipRecovery=false`), checkpoints the recovery action in SQLite before
 * reading a single page, and resumes any unfinished recovery automatically on `sync()`.
 *
 * Consequently:
 * - An existing initialized DB (`hasReusableDb=true`) is always reopened with
 *   `skipRecovery=true` and updated via normal refresh (`reconnectServer` + `sync`).
 *   It is never wiped or rescanned automatically on open.
 * - A fresh DB (`hasReusableDb=false`) runs seed-mailbox recovery (`skipRecovery=false`)
 *   when the wallet was loaded from a seed (import / backup restore / session rebuild),
 *   and skips it (`skipRecovery=true`) for brand-new wallets generated in-app.
 * - Any later mailbox rescan or session rebuild is strictly user-initiated from the
 *   VTXO Management screen (Rescan Mailbox, Rebuild Session, or Ark DB import).
 */
object ArkMailboxRecoveryPolicy {
    const val SCANNED_MARKER_NAME = "ibis-mailbox-scanned"
    const val PENDING_MARKER_NAME = "ibis-mailbox-pending"

    /**
     * Bark 0.7.1 default gap limit (250) and Ibis' own key-restore ceiling (1024).
     * A `foreign` mailbox id is most likely our own VTXO whose key sits beyond the
     * configured run of unused indices; retrying it needs a wider gap.
     */
    const val MIN_RECOVERY_KEY_GAP_LIMIT = 250
    const val MAX_RECOVERY_KEY_GAP_LIMIT = 1024
    const val RECOVERY_KEY_GAP_MARGIN = 8

    /**
     * Wider gap for retrying `foreign` ids. Covers every index this install has
     * revealed (plus a margin) without making the default open scan wider. With
     * no recorded history (a fresh restore) use the cap, since the ids may have
     * been revealed by another device.
     */
    fun recoveryKeyGapLimit(recordedMaxRevealedIndex: Int): UInt {
        if (recordedMaxRevealedIndex < 0) return MAX_RECOVERY_KEY_GAP_LIMIT.toUInt()
        val target = recordedMaxRevealedIndex + RECOVERY_KEY_GAP_MARGIN
        return target
            .coerceIn(MIN_RECOVERY_KEY_GAP_LIMIT, MAX_RECOVERY_KEY_GAP_LIMIT)
            .toUInt()
    }

    /**
     * Merge a `Wallet.recoverVtxos` retry into the original open-time report.
     *
     * Bark returns a fresh report covering only the retried ids, so replacing the
     * full report would lose the original skipped/exited/foreign buckets and
     * could make an incomplete scan look complete. Retried ids are removed from
     * every original bucket and re-bucketed from the retry result.
     */
    fun mergeRecoveryReports(
        original: RecoveryReport,
        retry: RecoveryReport,
        retriedIds: Collection<String>,
    ): RecoveryReport {
        val retried =
            retriedIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (retried.isEmpty()) return original

        fun mergeBucket(
            originalBucket: RecoveryBucket,
            retryBucket: RecoveryBucket,
        ): RecoveryBucket {
            val kept =
                originalBucket.vtxoIds
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && it !in retried }
            val added =
                retryBucket.vtxoIds
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
            val ids = (kept + added).distinct()
            // Per-id amounts are not exposed; totalSats is best-effort and unused
            // by the UI (which reports bucket counts).
            val total =
                when {
                    kept.isEmpty() -> retryBucket.totalSats
                    added.isEmpty() -> originalBucket.totalSats
                    else -> originalBucket.totalSats + retryBucket.totalSats
                }
            return RecoveryBucket(vtxoIds = ids, totalSats = total)
        }

        val recovered = mergeBucket(original.recovered, retry.recovered)
        val skipped = mergeBucket(original.skipped, retry.skipped)
        val foreign = mergeBucket(original.foreign, retry.foreign)
        val failed = mergeBucket(original.failed, retry.failed)
        val exited = mergeBucket(original.exited, retry.exited)
        val notFound = mergeBucket(original.notFound, retry.notFound)
        val abandoned = mergeBucket(original.abandoned, retry.abandoned)
        return RecoveryReport(
            recovered = recovered,
            skipped = skipped,
            foreign = foreign,
            failed = failed,
            exited = exited,
            notFound = notFound,
            abandoned = abandoned,
            // Matches bark's 0.9 definition: no undecided leftovers of any kind.
            isComplete = failed.vtxoIds.isEmpty() &&
                foreign.vtxoIds.isEmpty() &&
                abandoned.vtxoIds.isEmpty(),
        )
    }

    /**
     * The sidecar may write the scanned marker only when the fresh mailbox scan
     * completed and every recovered VTXO is visible in the live session. A
     * failed scan, an import failure, or recovered-but-not-applied state must
     * never mark the DB scanned.
     */
    fun shouldMarkSidecarScanned(
        reportPresent: Boolean,
        isComplete: Boolean,
        scanFailed: Boolean,
        importFailed: Boolean,
        recoveredCount: Int,
        liveSpendableSats: Long,
        liveVtxoCount: Int,
        livePendingSats: Long = 0L,
        livePendingCount: Int = 0,
        liveClaimableCount: Int = 0,
    ): Boolean {
        if (scanFailed || importFailed) return false
        if (recoveredCount > 0 &&
            recoveredButNotApplied(
                recoveredCount = recoveredCount,
                liveSpendableSats = liveSpendableSats,
                liveVtxoCount = liveVtxoCount,
                livePendingSats = livePendingSats,
                livePendingCount = livePendingCount,
                liveClaimableCount = liveClaimableCount,
            )
        ) {
            return false
        }
        return shouldMarkMailboxScanned(
            reportPresent = reportPresent,
            recoveredCount = recoveredCount,
            liveSpendableSats = liveSpendableSats,
            liveVtxoCount = liveVtxoCount,
            isComplete = isComplete,
        )
    }

    /**
     * An existing initialized Bark DB always skips open-time seed recovery unless the
     * user explicitly forced a rebuild/rescan. Bark 0.9+ checkpoints an unfinished
     * recovery inside `db.sqlite` and resumes it on regular `sync()`, so an existing
     * DB never needs to be rescanned or wiped on open.
     *
     * A fresh DB (`hasReusableDb = false`) runs seed recovery unless [skipInitialScan]
     * is set (freshly generated wallet with no prior seed history).
     */
    fun canSkipMailboxRecovery(
        hasReusableDb: Boolean,
        hasScannedMarker: Boolean = false,
        cachedHasFunds: Boolean = false,
        forceMailbox: Boolean = false,
        initialScanPending: Boolean = false,
        skipInitialScan: Boolean = false,
    ): Boolean {
        if (forceMailbox) return false
        return hasReusableDb || skipInitialScan
    }

    /** Ordinary opens never wipe an existing Bark DB; only explicit forced rebuilds may wipe. */
    fun shouldWipeForMailboxRescan(
        hasReusableDb: Boolean,
        hasScannedMarker: Boolean = false,
        cachedHasFunds: Boolean = false,
        initialScanPending: Boolean = false,
    ): Boolean = false

    /** Wallet Management / recovered-but-not-applied - always recreate the session DB. */
    fun shouldWipeForForcedMailboxRescan(hasReusableDb: Boolean): Boolean = hasReusableDb

    /**
     * Live VTXOs / balances only. Movement history lives in SecureStorage independently
     * of `db.sqlite` and must not prove the session already imported mailbox funds.
     */
    fun cachedHasRecoverableFunds(
        spendableSats: Long,
        pendingInRoundSats: Long,
        pendingBoardSats: Long,
        pendingExitSats: Long,
        claimableLightningReceiveSats: Long,
        vtxoCount: Int,
    ): Boolean =
        spendableSats > 0L ||
            pendingInRoundSats > 0L ||
            pendingBoardSats > 0L ||
            pendingExitSats > 0L ||
            claimableLightningReceiveSats > 0L ||
            vtxoCount > 0

    /**
     * Import may skip mailbox only when the zip has a real Bark DB and evidence of
     * funds (manifest spendable, or sidecar history with a positive net). Empty /
     * unfunded zips must open with a mailbox scan.
     */
    fun shouldMarkImportedMailboxScanned(
        hasReusableDb: Boolean,
        importedSpendableSats: Long,
        importedHistoryHasFunds: Boolean,
    ): Boolean =
        hasReusableDb && (importedSpendableSats > 0L || importedHistoryHasFunds)

    /**
     * Plaintext legacy zips always rescan even when fingerprint-bound - the
     * manifest fingerprint is a hint, not authentication. Only encrypted (GCM
     * auth passed) + bound imports may skip the scan. Unbound imports always
     * rescan.
     */
    fun shouldForceImportMailboxScan(
        manifestBound: Boolean,
        wasEncrypted: Boolean,
    ): Boolean = !manifestBound || !wasEncrypted

    /**
     * Installed import must never skip recovery unless it was actually marked
     * scanned (encrypted + bound + funded). This closes the gap where an old
     * encrypted-but-unfunded backup left the marker unset yet a funded paint
     * cache could still suppress the next mailbox scan.
     */
    fun shouldForceImportMailboxScanAfterInstall(
        manifestBound: Boolean,
        wasEncrypted: Boolean,
        secureScanMark: Boolean,
    ): Boolean = shouldForceImportMailboxScan(manifestBound, wasEncrypted) || !secureScanMark

    fun shouldMarkImportedMailboxScannedSecure(
        manifestBound: Boolean,
        wasEncrypted: Boolean,
        hasReusableDb: Boolean,
        importedSpendableSats: Long,
        importedHistoryHasFunds: Boolean,
    ): Boolean =
        manifestBound &&
            wasEncrypted &&
            shouldMarkImportedMailboxScanned(
                hasReusableDb = hasReusableDb,
                importedSpendableSats = importedSpendableSats,
                importedHistoryHasFunds = importedHistoryHasFunds,
            )

    /**
     * A failed scan ([scanFailed]) is never success - Bark 0.7.0 reports it via
     * `Wallet.recoveryStatus()` separately from a scan that never ran, so funds
     * may be missing until a retry succeeds.
     */
    fun isSuccessfulMailboxReport(
        reportPresent: Boolean,
        isComplete: Boolean,
        scanWasExpected: Boolean,
        scanFailed: Boolean = false,
    ): Boolean {
        if (scanFailed) return false
        if (!reportPresent) {
            return !scanWasExpected
        } else {
            return isComplete
        }
    }

    fun recoveredButNotApplied(
        recoveredCount: Int,
        liveSpendableSats: Long,
        liveVtxoCount: Int,
        livePendingSats: Long = 0L,
        livePendingCount: Int = 0,
        liveClaimableCount: Int = 0,
    ): Boolean =
        recoveredCount > 0 &&
            liveSpendableSats <= 0L &&
            liveVtxoCount <= 0 &&
            livePendingSats <= 0L &&
            livePendingCount <= 0 &&
            liveClaimableCount <= 0

    fun shouldMarkMailboxScanned(
        reportPresent: Boolean,
        recoveredCount: Int,
        liveSpendableSats: Long,
        liveVtxoCount: Int,
        isComplete: Boolean = true,
    ): Boolean {
        if (!reportPresent) return false
        // An incomplete/failed scan must never mark the DB scanned, even when
        // it recovered nothing - otherwise future opens skip the rescan.
        if (!isComplete) return false
        if (recoveredCount <= 0) return true
        return liveSpendableSats > 0L || liveVtxoCount > 0
    }

}
