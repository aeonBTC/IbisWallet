package github.aeonbtc.ibiswallet.data.repository

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import uniffi.bark.RecoveryBucket
import uniffi.bark.RecoveryReport

class ArkMailboxRecoveryPolicyTest : FunSpec({

    test("existing initialized DB always skips open-time mailbox recovery") {
        ArkMailboxRecoveryPolicy.canSkipMailboxRecovery(
            hasReusableDb = true,
            hasScannedMarker = false,
            cachedHasFunds = false,
            forceMailbox = false,
            initialScanPending = true,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.canSkipMailboxRecovery(
            hasReusableDb = true,
            hasScannedMarker = true,
            cachedHasFunds = true,
            forceMailbox = false,
            initialScanPending = false,
        ) shouldBe true
    }

    test("fresh seed DB runs initial mailbox recovery unless freshly generated") {
        ArkMailboxRecoveryPolicy.canSkipMailboxRecovery(
            hasReusableDb = false,
            forceMailbox = false,
            skipInitialScan = false,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.canSkipMailboxRecovery(
            hasReusableDb = false,
            forceMailbox = false,
            skipInitialScan = true,
        ) shouldBe true
    }

    test("force mailbox never skips even on existing or freshly generated wallets") {
        ArkMailboxRecoveryPolicy.canSkipMailboxRecovery(
            hasReusableDb = true,
            hasScannedMarker = true,
            cachedHasFunds = true,
            forceMailbox = true,
            initialScanPending = false,
            skipInitialScan = true,
        ) shouldBe false
    }

    test("ordinary open never wipes an existing DB") {
        ArkMailboxRecoveryPolicy.shouldWipeForMailboxRescan(
            hasReusableDb = true,
            hasScannedMarker = false,
            cachedHasFunds = false,
            initialScanPending = true,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldWipeForMailboxRescan(
            hasReusableDb = true,
            hasScannedMarker = false,
            cachedHasFunds = false,
            initialScanPending = false,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldWipeForMailboxRescan(
            hasReusableDb = true,
            hasScannedMarker = false,
            cachedHasFunds = true,
            initialScanPending = true,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldWipeForMailboxRescan(
            hasReusableDb = true,
            hasScannedMarker = true,
            cachedHasFunds = false,
            initialScanPending = true,
        ) shouldBe false
    }
    test("null report is success only when a scan was not expected") {
        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
            reportPresent = false,
            isComplete = false,
            scanWasExpected = false,
        ) shouldBe true
    }

    test("null report is failure when a mailbox scan was expected") {
        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
            reportPresent = false,
            isComplete = false,
            scanWasExpected = true,
        ) shouldBe false
    }

    test("incomplete report is not success") {
        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
            reportPresent = true,
            isComplete = false,
            scanWasExpected = true,
        ) shouldBe false
    }

    test("failed scan is never success, even when no scan was expected") {
        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
            reportPresent = false,
            isComplete = false,
            scanWasExpected = false,
            scanFailed = true,
        ) shouldBe false
    }

    test("failed scan with a stale report is failure") {
        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
            reportPresent = true,
            isComplete = true,
            scanWasExpected = true,
            scanFailed = true,
        ) shouldBe false
    }

    test("complete report without scan failure is success") {
        ArkMailboxRecoveryPolicy.isSuccessfulMailboxReport(
            reportPresent = true,
            isComplete = true,
            scanWasExpected = true,
            scanFailed = false,
        ) shouldBe true
    }

    test("recovered ids with empty live state were not applied") {
        ArkMailboxRecoveryPolicy.recoveredButNotApplied(
            recoveredCount = 2,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe true
    }

    test("zero recovered with empty live state is not an apply failure") {
        ArkMailboxRecoveryPolicy.recoveredButNotApplied(
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
    }

    test("mark after empty recovered report") {
        ArkMailboxRecoveryPolicy.shouldMarkMailboxScanned(
            reportPresent = true,
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe true
    }

    test("do not mark recovered ids until they appear live") {
        ArkMailboxRecoveryPolicy.shouldMarkMailboxScanned(
            reportPresent = true,
            recoveredCount = 2,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkMailboxScanned(
            reportPresent = true,
            recoveredCount = 2,
            liveSpendableSats = 1_000L,
            liveVtxoCount = 0,
        ) shouldBe true
    }

    test("forced mailbox wipe recreates any reusable DB") {
        ArkMailboxRecoveryPolicy.shouldWipeForForcedMailboxRescan(hasReusableDb = true) shouldBe true
        ArkMailboxRecoveryPolicy.shouldWipeForForcedMailboxRescan(hasReusableDb = false) shouldBe false
    }

    test("movements-only cache is not recoverable funds") {
        ArkMailboxRecoveryPolicy.cachedHasRecoverableFunds(
            spendableSats = 0L,
            pendingInRoundSats = 0L,
            pendingBoardSats = 0L,
            pendingExitSats = 0L,
            claimableLightningReceiveSats = 0L,
            vtxoCount = 0,
        ) shouldBe false
    }

    test("live VTXOs or spendable count as recoverable funds") {
        ArkMailboxRecoveryPolicy.cachedHasRecoverableFunds(
            spendableSats = 1_000L,
            pendingInRoundSats = 0L,
            pendingBoardSats = 0L,
            pendingExitSats = 0L,
            claimableLightningReceiveSats = 0L,
            vtxoCount = 0,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.cachedHasRecoverableFunds(
            spendableSats = 0L,
            pendingInRoundSats = 0L,
            pendingBoardSats = 0L,
            pendingExitSats = 0L,
            claimableLightningReceiveSats = 0L,
            vtxoCount = 1,
        ) shouldBe true
    }

    test("import marks mailbox scanned only when funded") {
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScanned(
            hasReusableDb = true,
            importedSpendableSats = 0L,
            importedHistoryHasFunds = false,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScanned(
            hasReusableDb = true,
            importedSpendableSats = 500L,
            importedHistoryHasFunds = false,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScanned(
            hasReusableDb = true,
            importedSpendableSats = 0L,
            importedHistoryHasFunds = true,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScanned(
            hasReusableDb = false,
            importedSpendableSats = 500L,
            importedHistoryHasFunds = true,
        ) shouldBe false
    }

    test("plaintext legacy imports always force mailbox scan even when bound") {
        ArkMailboxRecoveryPolicy.shouldForceImportMailboxScan(
            manifestBound = true,
            wasEncrypted = false,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.shouldForceImportMailboxScan(
            manifestBound = false,
            wasEncrypted = true,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.shouldForceImportMailboxScan(
            manifestBound = true,
            wasEncrypted = true,
        ) shouldBe false
    }

    test("secure import mark requires encrypted bound funded DB") {
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScannedSecure(
            manifestBound = true,
            wasEncrypted = true,
            hasReusableDb = true,
            importedSpendableSats = 500L,
            importedHistoryHasFunds = false,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScannedSecure(
            manifestBound = true,
            wasEncrypted = false,
            hasReusableDb = true,
            importedSpendableSats = 500L,
            importedHistoryHasFunds = false,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkImportedMailboxScannedSecure(
            manifestBound = false,
            wasEncrypted = true,
            hasReusableDb = true,
            importedSpendableSats = 500L,
            importedHistoryHasFunds = false,
        ) shouldBe false
    }

    test("unfunded secure import still forces recovery after install") {
        ArkMailboxRecoveryPolicy.shouldForceImportMailboxScanAfterInstall(
            manifestBound = true,
            wasEncrypted = true,
            secureScanMark = false,
        ) shouldBe true
        ArkMailboxRecoveryPolicy.shouldForceImportMailboxScanAfterInstall(
            manifestBound = true,
            wasEncrypted = true,
            secureScanMark = true,
        ) shouldBe false
    }

    test("retry merge moves failed ids into recovered and preserves exited") {
        val original = recoveryReport(failed = listOf("a"), exited = listOf("x"))
        val retry = recoveryReport(recovered = listOf("a"))

        val merged = ArkMailboxRecoveryPolicy.mergeRecoveryReports(original, retry, listOf("a"))

        merged.recovered.vtxoIds shouldBe listOf("a")
        merged.failed.vtxoIds shouldBe emptyList()
        merged.exited.vtxoIds shouldBe listOf("x")
        merged.isComplete shouldBe true
    }

    test("retry merge keeps a foreign result incomplete") {
        val original = recoveryReport(failed = listOf("a"))
        val retry = recoveryReport(foreign = listOf("a"))

        val merged = ArkMailboxRecoveryPolicy.mergeRecoveryReports(original, retry, listOf("a"))

        merged.failed.vtxoIds shouldBe emptyList()
        merged.foreign.vtxoIds shouldBe listOf("a")
        merged.isComplete shouldBe false
    }

    test("retry merge keeps buckets for ids that were not retried") {
        val original =
            recoveryReport(
                failed = listOf("a", "b"),
                skipped = listOf("s"),
                exited = listOf("x"),
            )
        val retry = recoveryReport(recovered = listOf("a"))

        val merged = ArkMailboxRecoveryPolicy.mergeRecoveryReports(original, retry, listOf("a"))

        merged.recovered.vtxoIds shouldBe listOf("a")
        merged.failed.vtxoIds shouldBe listOf("b")
        merged.skipped.vtxoIds shouldBe listOf("s")
        merged.exited.vtxoIds shouldBe listOf("x")
        merged.isComplete shouldBe false
    }

    test("recovery gap limit covers recorded keys and caps at 1024") {
        ArkMailboxRecoveryPolicy.recoveryKeyGapLimit(-1) shouldBe 1024u
        ArkMailboxRecoveryPolicy.recoveryKeyGapLimit(0) shouldBe 250u
        ArkMailboxRecoveryPolicy.recoveryKeyGapLimit(300) shouldBe 308u
        ArkMailboxRecoveryPolicy.recoveryKeyGapLimit(10_000) shouldBe 1024u
    }

    test("sidecar never marks scanned after a failed scan or import") {
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = true,
            isComplete = true,
            scanFailed = true,
            importFailed = false,
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = true,
            isComplete = true,
            scanFailed = false,
            importFailed = true,
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = true,
            isComplete = false,
            scanFailed = false,
            importFailed = false,
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = false,
            isComplete = true,
            scanFailed = false,
            importFailed = false,
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
    }

    test("sidecar does not mark scanned when recovered funds did not appear") {
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = true,
            isComplete = true,
            scanFailed = false,
            importFailed = false,
            recoveredCount = 2,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe false
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = true,
            isComplete = true,
            scanFailed = false,
            importFailed = false,
            recoveredCount = 2,
            liveSpendableSats = 500L,
            liveVtxoCount = 1,
        ) shouldBe true
    }

    test("a complete sidecar scan with no recoveries marks the DB scanned") {
        ArkMailboxRecoveryPolicy.shouldMarkSidecarScanned(
            reportPresent = true,
            isComplete = true,
            scanFailed = false,
            importFailed = false,
            recoveredCount = 0,
            liveSpendableSats = 0L,
            liveVtxoCount = 0,
        ) shouldBe true
    }

})

private fun recoveryReport(
    recovered: List<String> = emptyList(),
    skipped: List<String> = emptyList(),
    foreign: List<String> = emptyList(),
    failed: List<String> = emptyList(),
    exited: List<String> = emptyList(),
): RecoveryReport =
    RecoveryReport(
        recovered = RecoveryBucket(recovered, 0u),
        skipped = RecoveryBucket(skipped, 0u),
        foreign = RecoveryBucket(foreign, 0u),
        failed = RecoveryBucket(failed, 0u),
        exited = RecoveryBucket(exited, 0u),
        notFound = RecoveryBucket(emptyList(), 0u),
        abandoned = RecoveryBucket(emptyList(), 0u),
        isComplete = failed.isEmpty() && foreign.isEmpty(),
    )
