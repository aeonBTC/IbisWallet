package github.aeonbtc.ibiswallet.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import github.aeonbtc.ibiswallet.MainActivity
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.model.ArkAutoDbBackupInfo
import github.aeonbtc.ibiswallet.data.model.ArkEmergencyExitFeeQuote
import github.aeonbtc.ibiswallet.data.model.ArkLifecycleState
import github.aeonbtc.ibiswallet.data.model.ArkMailboxRescanSnapshot
import github.aeonbtc.ibiswallet.data.model.ArkOnchainUtxo
import github.aeonbtc.ibiswallet.data.model.ArkPresignedExitPlan
import github.aeonbtc.ibiswallet.data.model.ArkPresignedExitStatus
import github.aeonbtc.ibiswallet.data.model.ArkRemainingExitTransactions
import github.aeonbtc.ibiswallet.data.model.ArkVtxo
import github.aeonbtc.ibiswallet.data.model.ArkWalletState
import github.aeonbtc.ibiswallet.data.repository.ArkBarkMappers
import github.aeonbtc.ibiswallet.data.repository.ArkUnilateralExitPolicy
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.IbisConfirmDialog
import github.aeonbtc.ibiswallet.ui.components.CompactDropdownField
import github.aeonbtc.ibiswallet.ui.components.DropdownOptionText
import github.aeonbtc.ibiswallet.ui.components.ExpandableSectionHeader
import github.aeonbtc.ibiswallet.ui.components.IbisDropdownMenuItem
import github.aeonbtc.ibiswallet.ui.components.IbisTextField
import github.aeonbtc.ibiswallet.ui.components.SquareToggle
import github.aeonbtc.ibiswallet.ui.theme.ArkRust
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.TextTertiary
import github.aeonbtc.ibiswallet.ui.theme.WarningYellow
import github.aeonbtc.ibiswallet.util.SecureClipboard
import github.aeonbtc.ibiswallet.viewmodel.ArkDbTransferProgress
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArkLifecycleScreen(
    arkState: ArkWalletState,
    lifecycleState: ArkLifecycleState,
    denomination: String,
    privacyMode: Boolean,
    dateFormat: String = SecureStorage.DATE_FORMAT_MM_DD_YY,
    autoDelegatedRefreshEnabled: Boolean = false,
    onAutoDelegatedRefreshEnabledChange: (Boolean) -> Unit = {},
    autoBoardEnabled: Boolean = false,
    onAutoBoardEnabledChange: (Boolean) -> Unit = {},
    autoDbBackupEnabled: Boolean = true,
    onAutoDbBackupEnabledChange: (Boolean) -> Unit = {},
    autoDbBackupFolderUri: String? = null,
    autoDbBackupLastMs: Long = 0L,
    latestAutoDbBackup: ArkAutoDbBackupInfo? = null,
    autoDbBackupLoading: Boolean = false,
    onPickAutoDbBackupFolder: () -> Unit = {},
    onRescanMailbox: () -> Unit = {},
    /** Rebuild the off-chain session without touching the on-chain DB. */
    onRebuildSession: () -> Unit = {},
    /** Last persisted mailbox rescan result; the card survives screen exits. */
    lastMailboxRescan: ArkMailboxRescanSnapshot? = null,
    /** True while a refresh round, exit, board, or Lightning flow is in flight - rescan waits. */
    rescanBlocked: Boolean = false,
    onPrepareRefresh: (List<String>) -> Unit,
    onExecuteRefresh: (useScheduled: Boolean) -> Unit,
    /** Explicit recovery for a refresh participation whose submission outcome was lost. */
    onClearStaleRefresh: () -> Unit = {},
    /** Explicit recovery for an unaccepted, not-on-chain saved claim journal. */
    onDiscardPendingClaim: () -> Unit = {},
    onExportArkDb: (Uri) -> Unit = {},
    onImportArkDb: (Uri) -> Unit = {},
    dbTransferInProgress: ArkDbTransferProgress? = null,
    onStartExit: (List<String>, Boolean) -> Unit,
    onProgressExits: () -> Unit,
    onCancelExits: (List<String>) -> Unit = {},
    /** True when the wallet lacks backup protection - starting an exit needs risk ack. */
    requireExitBackupAck: Boolean = false,
    /** Refresh the live exit fee rate so the start-review preview matches spend. */
    onRefreshExitFeeRate: () -> Unit = {},
    /** Authoritative Bark exit-cost quote for the start-review dialog ids. */
    emergencyExitFeeQuote: ArkEmergencyExitFeeQuote? = null,
    onRefreshEmergencyExitFeeQuote: (List<String>) -> Unit = {},
    /** Read-only list of exit txs Bark still needs confirmed (process lifetime). */
    remainingExitTransactions: ArkRemainingExitTransactions? = null,
    onLoadRemainingExitTransactions: (List<String>) -> Unit = {},
    onClearRemainingExitTransactions: () -> Unit = {},
    /** Presigned emergency-exit plan (persisted per wallet, executed by hand). */
    presignedExitPlan: ArkPresignedExitPlan? = null,
    onPresignExitPlan: (List<String>) -> Unit = {},
    onClearPresignedExitPlan: () -> Unit = {},
    onExportPresignedExitPlan: (Uri) -> Unit = {},
    /** Serialized plan document for the clipboard; null when nothing is signed. */
    onCopyPresignedExitPlan: () -> String? = { null },
    onPrepareClaim: (String, List<String>, Long?) -> Unit,
    onExecuteClaim: () -> Unit,
    onBoardAll: () -> Unit = {},
    onBoardAmount: (Long) -> Unit = {},
    onRecoverOnchain: () -> Unit = {},
    /** Recover only the given "txid:vout" deposits (empty/null means all). */
    onRecoverSelectedOnchain: (List<String>) -> Unit = {},
    unilateralExitUnavailable: Boolean = false,
    /** Layer 1 receive address shown in the recover confirmation dialog. */
    recoverDestinationAddress: String? = null,
    /** Called when opening recover dialog if L1 address is missing. */
    onEnsureRecoverAddress: () -> Unit = {},
    isBoarding: Boolean = false,
    isRecoveringOnchain: Boolean = false,
    onReset: () -> Unit,
    onBack: () -> Unit = {},
    initialTab: String? = null,
) {
    // null ids = recover every confirmed deposit; a list = recover only those.
    var recoverRequest by remember { mutableStateOf<ArkRecoverRequest?>(null) }
    var showDiscardClaimConfirm by remember { mutableStateOf(false) }
    var showRebuildConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val mainActivity = context as? MainActivity
    val suggestedExportName =
        remember {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            "ibis-ark-db-$stamp.zip"
        }
    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/zip"),
        ) { uri: Uri? ->
            uri?.let(onExportArkDb)
        }
    val importLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri: Uri? ->
            uri?.let(onImportArkDb)
        }
    val presignPlanExportName =
        remember {
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            "ibis-ark-exit-plan-$stamp.json"
        }
    val presignExportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json"),
        ) { uri: Uri? ->
            uri?.let(onExportPresignedExitPlan)
        }
    val latestBackup = latestAutoDbBackup
    val latestBackupTime =
        remember(latestBackup?.timestampMs, autoDbBackupLastMs, dateFormat) {
            val ms = latestBackup?.timestampMs?.takeIf { it > 0L } ?: autoDbBackupLastMs
            if (ms <= 0L) {
                null
            } else {
                formatFullTimestamp(ms, dateFormat)
            }
        }
    val autoDbBackupFolderPath =
        remember(autoDbBackupFolderUri, context) {
            autoDbBackupFolderUri
                ?.takeIf { it.isNotBlank() }
                ?.let { resolveSafTreeDisplayPath(context, it) }
                ?.let { shortenBackupLocationPath(it) }
        }
    val latestBackupSizeLabel =
        remember(latestBackup?.sizeBytes) {
            latestBackup?.let { formatArkBackupSize(it.sizeBytes) }
        }
    var showDirectoryLinkedToast by remember { mutableStateOf(false) }
    var previousAutoDbBackupFolderUri by remember { mutableStateOf(autoDbBackupFolderUri) }
    LaunchedEffect(autoDbBackupFolderUri) {
        val previous = previousAutoDbBackupFolderUri
        previousAutoDbBackupFolderUri = autoDbBackupFolderUri
        val linkedNow = !autoDbBackupFolderUri.isNullOrBlank()
        val justLinked =
            linkedNow &&
                autoDbBackupFolderUri != previous
        if (justLinked) {
            showDirectoryLinkedToast = true
            kotlinx.coroutines.delay(DIRECTORY_LINKED_TOAST_MS.milliseconds)
            showDirectoryLinkedToast = false
        } else if (!linkedNow) {
            showDirectoryLinkedToast = false
        }
    }
    val useSats = denomination == SecureStorage.DENOMINATION_SATS
    var selectedRefresh by remember(arkState.walletId) { mutableStateOf(setOf<String>()) }
    var showRefreshReview by rememberSaveable(arkState.walletId) { mutableStateOf(false) }
    var closedPendingRefresh by rememberSaveable(arkState.walletId) { mutableStateOf(false) }
    // Start-exit selection only - never seeded from claimable ids.
    var selectedExit by remember(arkState.walletId) { mutableStateOf(setOf<String>()) }
    var claimAddress by rememberSaveable(arkState.walletId) { mutableStateOf("") }
    // Blank = auto (live network rate); digits only, clamped to 200 downstream.
    var claimFeeRateText by rememberSaveable { mutableStateOf("") }
    // Last-flow-wins gates - lifecycleState is shared across tabs, so an inline
    // result is only shown on the tab whose action produced it. Otherwise the
    // mailbox rescan report (Completed detail) leaks into the Exit card, and
    // exit results leak into the rescan card.
    var exitResultArmed by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        arkState.vtxos,
        arkState.pendingRefreshVtxoIds,
    ) {
        val pendingIds = arkState.pendingRefreshVtxoIds.toSet()
        val selectableIds =
            arkState.vtxos
                .filter {
                    ArkBarkMappers.isSpendableLabel(it.state) && it.id !in pendingIds
                }
                .map { it.id }
                .toSet()
        // Nothing is ever pre-selected - the user picks the refresh set.
        selectedRefresh = selectedRefresh.intersect(selectableIds)
    }
    LaunchedEffect(arkState.vtxos.map { it.id }, arkState.pendingRefreshVtxoIds) {
        // Pending-refresh VTXOs are locked by the round - never exit-selectable.
        val eligible = arkState.vtxos.map { it.id }.toSet() - arkState.pendingRefreshVtxoIds.toSet()
        selectedExit = selectedExit.intersect(eligible)
    }
    LaunchedEffect(lifecycleState, closedPendingRefresh) {
        if (
            closedPendingRefresh &&
            (lifecycleState is ArkLifecycleState.Completed || lifecycleState is ArkLifecycleState.Error)
        ) {
            closedPendingRefresh = false
            onReset()
        }
    }
    // Fresh wallet, fresh gates - never attribute one wallet's result to another.
    // (No Idle reset here - the rescan flow passes through Idle during its
    // internal loadWallet() before runMailboxRecoveryFullSync() lands the
    // report, so disarming on Idle would hide the result subcard.)
    LaunchedEffect(arkState.walletId) {
        exitResultArmed = false
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.loc_cdfc6e09),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.ark_lifecycle_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        val defaultTab =
            remember(initialTab) {
                runCatching {
                    initialTab?.let { ArkManageTab.valueOf(it) }
                }.getOrNull() ?: ArkManageTab.BOARDING
            }
        var selectedTab by rememberSaveable(initialTab) { mutableStateOf(defaultTab.name) }
        val currentTab =
            remember(selectedTab) {
                runCatching { ArkManageTab.valueOf(selectedTab) }.getOrDefault(ArkManageTab.BOARDING)
            }
        val pagerState =
            rememberPagerState(
                initialPage = currentTab.ordinal,
                pageCount = { ArkManageTab.entries.size },
            )
        val pagerScope = rememberCoroutineScope()
        LaunchedEffect(pagerState.settledPage) {
            selectedTab = ArkManageTab.entries[pagerState.settledPage].name
        }
        LaunchedEffect(selectedTab) {
            val target = currentTab.ordinal
            if (pagerState.currentPage != target || pagerState.targetPage != target) {
                pagerState.animateScrollToPage(target)
            }
        }

        ArkManageTabBar(
            current = currentTab,
            boardingLabel = stringResource(R.string.ark_manage_tab_boarding),
            refreshLabel = stringResource(R.string.ark_manage_tab_refresh),
            exitLabel = stringResource(R.string.ark_manage_tab_exit),
            backupLabel = stringResource(R.string.ark_manage_tab_backup),
            onSelect = { tab ->
                selectedTab = tab.name
                pagerScope.launch { pagerState.animateScrollToPage(tab.ordinal) }
            },
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (arkState.pendingClaimPresent) {
            OutlinedButton(
                onClick = { showDiscardClaimConfirm = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, ErrorRed.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed),
            ) {
                Text(stringResource(R.string.ark_claim_discard_saved))
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        HorizontalPager(
            state = pagerState,
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            key = { ArkManageTab.entries[it].name },
        ) { page ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
            ) {
                when (ArkManageTab.entries[page]) {
            ArkManageTab.BOARDING -> {
                ArkBoardingTabContent(
                    arkState = arkState,
                    useSats = denomination != SecureStorage.DENOMINATION_BTC,
                    privacyMode = privacyMode,
                    autoBoardEnabled = autoBoardEnabled,
                    onAutoBoardEnabledChange = onAutoBoardEnabledChange,
                    onBoardAll = onBoardAll,
                    onBoardAmount = onBoardAmount,
                    onRequestRecover = { ids ->
                        if (recoverDestinationAddress.isNullOrBlank()) {
                            onEnsureRecoverAddress()
                        }
                        recoverRequest = ArkRecoverRequest(ids)
                    },
                    isBoarding = isBoarding,
                    isRecoveringOnchain = isRecoveringOnchain,
                )
            }
            ArkManageTab.REFRESH -> {
                val tipHeight = arkState.chainTipHeight
                // Source of truth for badges / re-refresh lock - survives dialog close & Loading.
                val pendingRefreshIds =
                    remember(arkState.pendingRefreshVtxoIds) {
                        arkState.pendingRefreshVtxoIds.toSet()
                    }
                val isRescanning = dbTransferInProgress == ArkDbTransferProgress.RESCANNING
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.ark_refresh_new_title),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        // Expired-but-unswept VTXOs can still be submitted for a
                        // cooperative refresh - the ASP may include them. Exit
                        // is the guaranteed fallback if the round rejects them.
                        if (arkState.expiredVtxos.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.ark_refresh_expired_note),
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        // Include locked/in-round outputs so pending-refresh badges stay visible
                        // after Bark moves the VTXO out of Spendable mid-round.
                        val listedVtxos =
                            remember(arkState.vtxos, pendingRefreshIds) {
                                val spendable =
                                    arkState.vtxos.filter {
                                        ArkBarkMappers.isSpendableLabel(it.state)
                                    }
                                val pendingLocked =
                                    arkState.vtxos.filter { vtxo ->
                                        vtxo.id in pendingRefreshIds &&
                                            spendable.none { it.id == vtxo.id }
                                    }
                                (pendingLocked + spendable).distinctBy { it.id }
                            }
                        val refreshBusy =
                            lifecycleState is ArkLifecycleState.Loading ||
                                lifecycleState is ArkLifecycleState.InProgress
                        // Only block a new review while quote/submit is in-flight or the dialog is open.
                        val reviewOpen =
                            showRefreshReview ||
                                lifecycleState is ArkLifecycleState.Loading ||
                                lifecycleState is ArkLifecycleState.InProgress
                        val selectableSelected =
                            selectedRefresh.filter { it !in pendingRefreshIds }
                        val selectableAll =
                            remember(listedVtxos, pendingRefreshIds) {
                                listedVtxos
                                    .filter { it.id !in pendingRefreshIds }
                                    .map { it.id }
                            }

                        var refreshListExpanded by remember { mutableStateOf(false) }
                        if (listedVtxos.isEmpty()) {
                            Text(stringResource(R.string.ark_refresh_no_outputs), color = TextSecondary)
                        } else {
                            val visibleRefreshVtxos =
                                if (refreshListExpanded) {
                                    listedVtxos
                                } else {
                                    listedVtxos.take(REFRESH_VTXO_COLLAPSED_COUNT)
                                }
                            visibleRefreshVtxos.forEach { vtxo ->
                                // Badge only the VTXOs the user actually submitted.
                                val isPendingRefresh = vtxo.id in pendingRefreshIds
                                ArkVtxoSelectRow(
                                    amountLabel =
                                        if (privacyMode) ARK_HIDDEN_AMOUNT else formatArkAmount(vtxo.amountSats, useSats),
                                    expiryLabel = arkVtxoExpiryLabel(vtxo, tipHeight),
                                    selected =
                                        !isPendingRefresh && selectedRefresh.contains(vtxo.id),
                                    state = vtxo.state,
                                    pendingRefresh = isPendingRefresh,
                                    pendingRefreshLabel =
                                        if (isPendingRefresh) {
                                            arkState.pendingRefreshScheduledHeight?.let { height ->
                                                stringResource(
                                                    R.string.ark_refresh_vtxo_pending_scheduled,
                                                    height,
                                                )
                                            } ?: stringResource(R.string.ark_refresh_vtxo_pending_round)
                                        } else {
                                            null
                                        },
                                    onToggle = {
                                        // Pending round outputs cannot be selected / re-refreshed.
                                        if (isPendingRefresh) return@ArkVtxoSelectRow
                                        selectedRefresh =
                                            if (selectedRefresh.contains(vtxo.id)) {
                                                selectedRefresh - vtxo.id
                                            } else {
                                                selectedRefresh + vtxo.id
                                            }
                                    },
                                )
                            }
                            if (listedVtxos.size > REFRESH_VTXO_COLLAPSED_COUNT) {
                                TextButton(
                                    onClick = { refreshListExpanded = !refreshListExpanded },
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                ) {
                                    Text(
                                        text =
                                            if (refreshListExpanded) {
                                                stringResource(R.string.common_show_less)
                                            } else {
                                                stringResource(R.string.loc_0ee47e3c)
                                            },
                                        color = TextSecondary,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val targets = selectableSelected
                                        if (targets.isEmpty()) return@OutlinedButton
                                        onReset()
                                        showRefreshReview = true
                                        onPrepareRefresh(targets)
                                    },
                                    enabled =
                                        selectableSelected.isNotEmpty() &&
                                            !refreshBusy &&
                                            !reviewOpen &&
                                            !arkState.pendingRefreshUntargetedRound,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, BorderColor),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ArkRust),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ark_refresh_action),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = true,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val targets = selectableAll
                                        if (targets.isEmpty()) return@OutlinedButton
                                        onReset()
                                        showRefreshReview = true
                                        onPrepareRefresh(targets)
                                    },
                                    enabled =
                                        selectableAll.isNotEmpty() &&
                                            !refreshBusy &&
                                            !reviewOpen &&
                                            !arkState.pendingRefreshUntargetedRound,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, BorderColor),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ark_refresh_all),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = true,
                                    )
                                }
                            }
                        }
                        // A restored scheduled round hides its inputs, so neither the
                        // due list nor the badges can name it. Show the status and keep
                        // the explicit recovery reachable instead of a dead end.
                        if (arkState.pendingRefreshUntargetedRound) {
                            Text(
                                text = stringResource(
                                    if (arkState.pendingRefreshScheduledHeight != null) {
                                        R.string.ark_refresh_scheduled_title
                                    } else {
                                        R.string.ark_refresh_vtxo_pending_round
                                    },
                                ),
                                color = SuccessGreen,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (pendingRefreshIds.isNotEmpty() || arkState.pendingRefreshUntargetedRound) {
                            TextButton(
                                onClick = onClearStaleRefresh,
                                enabled = !refreshBusy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.ark_refresh_clear_stale),
                                    color = TextSecondary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ark_auto_delegated_refresh_title),
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = stringResource(R.string.ark_refresh_auto_short),
                                    color = TextSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            SquareToggle(
                                checked = autoDelegatedRefreshEnabled,
                                onCheckedChange = onAutoDelegatedRefreshEnabledChange,
                                checkedColor = ArkRust,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.ark_mailbox_rescan_action),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.ark_mailbox_rescan_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        if (isRescanning) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = ArkRust,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.ark_db_rescan_progress),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ArkRust,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        if (rescanBlocked) {
                            Text(
                                text = stringResource(R.string.ark_mailbox_rescan_blocked),
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarningYellow,
                            )
                        }
                        IbisButton(
                            onClick = {
                                exitResultArmed = false
                                onRescanMailbox()
                            },
                            enabled = arkState.isInitialized && dbTransferInProgress == null && !rescanBlocked,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ark_mailbox_rescan_action),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                        }
                        lastMailboxRescan?.let { snapshot ->
                            val scannedAt =
                                remember(snapshot.timestampMs, dateFormat) {
                                    formatFullTimestamp(snapshot.timestampMs, dateFormat)
                                }
                            val fallback =
                                if (snapshot.success) {
                                    stringResource(R.string.ark_mailbox_recovery_completed)
                                } else {
                                    stringResource(R.string.ark_mailbox_recovery_scan_failed)
                                }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.6f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ark_mailbox_rescan_result_title),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.ark_mailbox_rescan_result_at,
                                                scannedAt,
                                            ),
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        text = snapshot.detail.ifBlank { fallback },
                                        color = if (snapshot.success) SuccessGreen else ErrorRed,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.ark_rebuild_session_action),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.ark_rebuild_session_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        IbisButton(
                            onClick = { showRebuildConfirm = true },
                            enabled =
                                arkState.isInitialized &&
                                    dbTransferInProgress == null &&
                                    !rescanBlocked,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ark_rebuild_session_action),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }

                if (showRefreshReview) {
                    ArkRefreshReviewDialog(
                        state = lifecycleState,
                        useSats = useSats,
                        chainTipHeight = tipHeight,
                        roundIntervalSecs = arkState.roundIntervalSecs,
                        onExecuteRefresh = onExecuteRefresh,
                        onClose = {
                            closedPendingRefresh = lifecycleState is ArkLifecycleState.RefreshPending
                            showRefreshReview = false
                            // Pending stays tracked in the repository so the list keeps badges.
                            // Only clear Error/Completed dialog leftovers.
                            when (lifecycleState) {
                                is ArkLifecycleState.Error,
                                is ArkLifecycleState.Completed,
                                -> onReset()
                                is ArkLifecycleState.RefreshPending -> onReset()
                                else -> Unit
                            }
                        },
                        onReset = onReset,
                    )
                }
            }

            ArkManageTab.EXIT -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.ark_exit_title),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.ark_exit_asp_note),
                            color = ArkRust,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(R.string.ark_exit_warning),
                            color = TextTertiary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (unilateralExitUnavailable) {
                            Text(
                                text =
                                    stringResource(
                                        if (!arkState.onchainWalletOpen) {
                                            R.string.ark_error_onchain_wallet_unavailable
                                        } else {
                                            R.string.ark_error_passphrase_exit_unavailable
                                        },
                                    ),
                                color = TextTertiary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        // Bark exit registration lives in the session DB - the seed alone
                        // cannot restore an in-progress exit, and the repository refuses to
                        // start/advance a CPFP walk until a fresh checkpoint can be written.
                        // Surface the requirement here instead of failing after review.
                        val exitCheckpointFolderMissing = autoDbBackupFolderUri.isNullOrBlank()
                        if (exitCheckpointFolderMissing) {
                            Text(
                                text = stringResource(R.string.ark_exit_checkpoint_required),
                                color = WarningYellow,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (arkState.unrecoveredExitIds.isNotEmpty()) {
                            Text(
                                text =
                                    pluralStringResource(
                                        R.plurals.ark_exit_recovery_required_format,
                                        arkState.unrecoveredExitIds.size,
                                        arkState.unrecoveredExitIds.size,
                                    ),
                                color = ErrorRed,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        // Exit-eligible - spendable plus expired-but-unswept (still
                        // exitable per Bark docs; cooperative refresh of expired
                        // VTXOs may also still succeed - see the REFRESH tab).
                        val spendableIds =
                            ArkUnilateralExitPolicy.exitEligibleIds(
                                spendableVtxoIds =
                                    arkState.vtxos
                                        .filter {
                                            ArkBarkMappers.isSpendableLabel(it.state)
                                        }
                                        .map { it.id },
                                liveVtxos = arkState.expiredVtxos,
                                chainTipHeight = arkState.chainTipHeight,
                                // Round-locked and still-boarding outputs are never
                                // exitable. Bark already reports them Locked; excluding
                                // by id keeps a transient Spendable label from slipping
                                // one into the start set.
                                excludedVtxoIds =
                                    arkState.pendingRefreshVtxoIds + arkState.pendingBoardVtxoIds,
                            )
                        if (arkState.expiredVtxos.isNotEmpty()) {
                            Text(
                                text =
                                    pluralStringResource(
                                        R.plurals.ark_exit_expired_format,
                                        arkState.expiredVtxos.size,
                                        arkState.expiredVtxos.size,
                                        if (privacyMode) {
                                            ARK_HIDDEN_AMOUNT
                                        } else {
                                            formatArkAmount(
                                                arkState.expiredVtxos.sumOf { it.amountSats },
                                                useSats,
                                            )
                                        },
                                    ),
                                color = ErrorRed,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        // Bark entire-wallet exit grabs every spendable VTXO, including
                        // round-locked ones - block it while any refresh is pending.
                        val exitAllBlockedByPendingRefresh = arkState.pendingRefreshVtxoIds.isNotEmpty()
                        val canStartSelected =
                            !unilateralExitUnavailable &&
                                !exitCheckpointFolderMissing &&
                                ArkUnilateralExitPolicy.canStartSelectedExit(
                                    selectedVtxoIds = selectedExit,
                                    spendableVtxoIds = spendableIds,
                                )
                        val canStartEntire =
                            !unilateralExitUnavailable &&
                                !exitCheckpointFolderMissing &&
                                !exitAllBlockedByPendingRefresh &&
                                ArkUnilateralExitPolicy.canStartEntireExit(spendableIds)
                        val exitBusy = lifecycleState is ArkLifecycleState.InProgress
                        val hasPending =
                            ArkUnilateralExitPolicy.computeHasPendingExits(
                                barkHasPending = arkState.hasPendingExits,
                                exitStates = arkState.exitVtxos.map { it.state },
                            )
                        val hasClaimable = arkState.hasClaimableExits
                        val exitsNeedPush = arkState.exitVtxos.any { arkExitNeedsPush(it.state) }
                        val cancelableExitIds =
                            arkState.exitVtxos
                                .filter { ArkBarkMappers.canCancelLabel(it.state) }
                                .map { it.vtxoId }
                        val canCancelExits = cancelableExitIds.isNotEmpty()
                        val showProgressWithClaim =
                            ArkUnilateralExitPolicy.shouldShowProgressWithClaimable(
                                hasPendingExits = hasPending,
                                hasClaimableExits = hasClaimable,
                            )
                        val canQuoteClaim = ArkUnilateralExitPolicy.canQuoteClaim(claimAddress)
                        val pendingExitIds = arkState.exitVtxos.map { it.vtxoId }.toSet()
                        val pendingExitFee =
                            ArkUnilateralExitPolicy.estimateCpfpFeeSats(
                                ArkUnilateralExitPolicy.cpfpWeightsForExits(
                                    exitVtxoWeightsWu =
                                        arkState.exitVtxos
                                            .filter { it.vtxoId in pendingExitIds }
                                            .map { it.exitTxWeightWu },
                                    spendableWeightsWu =
                                        arkState.vtxos
                                            .filter { it.id in pendingExitIds }
                                            .map { it.exitTxWeightWu },
                                ),
                                feeRateSatPerVb =
                                    arkState.exitFeeRateSatPerVb.takeIf { it > 0L }
                                        ?: ArkUnilateralExitPolicy.PROGRESS_EXIT_FEE_RATE_SAT_VB,
                            )
                        val confirmedFeeBalance = arkState.onchainConfirmedSats.coerceAtLeast(0L)
                        var pendingExitConfirm by remember(arkState.walletId) {
                            mutableStateOf<Pair<List<String>, Boolean>?>(null)
                        }
                        var showProgressReview by remember(arkState.walletId) { mutableStateOf(false) }
                        var showClaimReview by remember(arkState.walletId) { mutableStateOf(false) }
                        var showCancelReview by remember(arkState.walletId) { mutableStateOf(false) }
                        // Read-only remaining-exit listing: expanded on demand, never persisted.
                        var showRemainingExits by rememberSaveable(arkState.walletId) { mutableStateOf(false) }

                        LaunchedEffect(pendingExitConfirm, arkState.onchainConfirmedSats, arkState.exitVtxos) {
                            val confirm = pendingExitConfirm
                            if (confirm != null) {
                                onRefreshExitFeeRate()
                                val (ids, entire) = confirm
                                onRefreshEmergencyExitFeeQuote(if (entire) spendableIds else ids)
                            }
                        }

                        LaunchedEffect(showProgressReview, arkState.onchainConfirmedSats, arkState.exitVtxos) {
                            if (showProgressReview) {
                                onRefreshExitFeeRate()
                                onRefreshEmergencyExitFeeQuote(pendingExitIds.toList())
                            }
                        }

                        LaunchedEffect(showRemainingExits, pendingExitIds) {
                            if (showRemainingExits) {
                                if (pendingExitIds.isEmpty()) {
                                    onClearRemainingExitTransactions()
                                } else {
                                    onLoadRemainingExitTransactions(pendingExitIds.toList())
                                }
                            }
                        }

                        LaunchedEffect(lifecycleState, showProgressReview) {
                            if (
                                showProgressReview &&
                                lifecycleState is ArkLifecycleState.ExitProgressing
                            ) {
                                showProgressReview = false
                            }
                        }

                        pendingExitConfirm?.let { (ids, entire) ->
                            val idSet = if (entire) spendableIds.toSet() else ids.toSet()
                            val exitVtxos = arkState.vtxos.filter { it.id in idSet }
                            val exitTotal = exitVtxos.sumOf { it.amountSats }
                            val estimatedFee =
                                ArkUnilateralExitPolicy.estimateCpfpFeeSats(
                                    exitVtxos.map { it.exitTxWeightWu },
                                    feeRateSatPerVb =
                                        arkState.exitFeeRateSatPerVb.takeIf { it > 0L }
                                            ?: ArkUnilateralExitPolicy.PROGRESS_EXIT_FEE_RATE_SAT_VB,
                                )
                            ArkExitStartReviewDialog(
                                vtxoCount = exitVtxos.size,
                                amountSats = exitTotal,
                                estimatedFeeSats = estimatedFee,
                                emergencyFeeQuote =
                                    emergencyExitFeeQuote?.takeIf { quote ->
                                        quote.vtxoIds.toSet() == idSet
                                    },
                                confirmedFeeBalanceSats = confirmedFeeBalance,
                                maxExitDepth = exitVtxos.maxOfOrNull { it.exitDepth } ?: 0,
                                exitDeltaBlocks = arkState.exitDeltaBlocks,
                                privacyMode = privacyMode,
                                useSats = useSats,
                                requireBackupAck = requireExitBackupAck,
                                onConfirm = {
                                    pendingExitConfirm = null
                                    exitResultArmed = true
                                    
                                    onStartExit(if (entire) spendableIds else ids, false)
                                },
                                onDismiss = { pendingExitConfirm = null },
                            )
                        }

                        if (showProgressReview) {
                            ArkExitProgressReviewDialog(
                                state = lifecycleState,
                                estimatedFeeSats = pendingExitFee,
                                privacyMode = privacyMode,
                                confirmedFeeBalanceSats = confirmedFeeBalance,
                                emergencyFeeQuote =
                                    emergencyExitFeeQuote?.takeIf { quote ->
                                        val active = pendingExitIds
                                         quote.vtxoIds.toSet() == active
                                    },
                                onConfirm = {
                                    exitResultArmed = true
                                    
                                    onProgressExits()
                                },
                                onDismiss = {
                                    if (lifecycleState !is ArkLifecycleState.InProgress) {
                                        showProgressReview = false
                                        onReset()
                                    }
                                },
                            )
                        }

                        if (showCancelReview) {
                            IbisConfirmDialog(
                                onDismissRequest = {
                                    if (lifecycleState !is ArkLifecycleState.InProgress) {
                                        showCancelReview = false
                                    }
                                },
                                title = stringResource(R.string.ark_exit_cancel_title),
                                message = stringResource(R.string.ark_exit_cancel_body),
                                confirmText = stringResource(R.string.ark_exit_cancel_action),
                                onConfirm = {
                                    showCancelReview = false
                                    exitResultArmed = true
                                    
                                    onCancelExits(cancelableExitIds)
                                },
                            )
                        }

                        if (showClaimReview) {
                            ArkExitClaimReviewDialog(
                                state = lifecycleState,
                                useSats = useSats,
                                privacyMode = privacyMode,
                                onConfirm = onExecuteClaim,
                                onDismiss = {
                                    if (
                                        lifecycleState !is ArkLifecycleState.Loading &&
                                        lifecycleState !is ArkLifecycleState.InProgress
                                    ) {
                                        showClaimReview = false
                                        onReset()
                                    }
                                },
                            )
                        }

                        // Start result banner - the start flow closes its review dialog on
                        // confirm and relies on this inline area. Without it, an Error /
                        // ExitStarted / ExitProgressing that lands while hasPending and
                        // hasClaimable are still false falls through to the selection
                        // list below with no feedback (spinner just disappears).
                        // Gated on exitResultArmed - lifecycleState is shared across
                        // tabs, so an unarmed banner would render other flows'
                        // results here (e.g. the mailbox rescan report).
                        if (exitResultArmed) {
                            (lifecycleState as? ArkLifecycleState.Error)?.let { errorState ->
                                Text(
                                    text = errorState.message,
                                    color = ErrorRed,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            (lifecycleState as? ArkLifecycleState.Completed)?.detail?.let { detail ->
                                Text(
                                    text = detail,
                                    color = SuccessGreen,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            (lifecycleState as? ArkLifecycleState.ExitStarted)?.let { started ->
                                Text(
                                    text =
                                        stringResource(
                                            R.string.ark_exit_started_title,
                                            started.vtxoIds.size,
                                        ),
                                    color = SuccessGreen,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            (lifecycleState as? ArkLifecycleState.ExitProgressing)?.let { progressing ->
                                if (!hasPending && !hasClaimable) {
                                    Text(
                                        text =
                                            pluralStringResource(
                                                R.plurals.ark_exit_pending_format,
                                                progressing.statuses.size,
                                                progressing.statuses.size,
                                                stringResource(R.string.ark_exit_status_in_progress),
                                            ),
                                        color = SuccessGreen,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        // Progressive - claim when ready; also keep Push if other exits still pending.
                        when {
                            exitBusy && exitResultArmed && !hasPending && !hasClaimable -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CircularProgressIndicator(
                                        color = ArkRust,
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.ark_exit_starting),
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            hasClaimable || hasPending -> {
                                if (hasPending) {
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.ark_exit_active_format,
                                                arkState.exitVtxos.size,
                                                if (privacyMode) {
                                                    ARK_HIDDEN_AMOUNT
                                                } else {
                                                    formatArkAmount(
                                                        arkState.exitVtxos.sumOf { it.amountSats },
                                                        useSats,
                                                    )
                                                },
                                            ),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text =
                                            stringResource(
                                                if (exitsNeedPush) {
                                                    R.string.ark_exit_ready_to_broadcast
                                                } else {
                                                    R.string.ark_exit_waiting_short
                                                },
                                        ),
                                        color = if (exitsNeedPush) ArkRust else TextSecondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    if (exitsNeedPush) {
                                        IbisPrimaryButton(
                                            onClick = {
                                                onReset()
                                                showProgressReview = true
                                            },
                                            enabled = !exitBusy && !unilateralExitUnavailable,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                            accentColor = ArkRust,
                                        ) {
                                            Text(stringResource(R.string.ark_exit_review_broadcast))
                                        }
                                    }
                                    if (canCancelExits) {
                                        OutlinedButton(
                                            onClick = { showCancelReview = true },
                                            enabled = !exitBusy && !unilateralExitUnavailable,
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, BorderColor),
                                            colors =
                                                ButtonDefaults.outlinedButtonColors(
                                                    contentColor = TextSecondary,
                                                ),
                                        ) {
                                            Text(stringResource(R.string.ark_exit_cancel_action))
                                        }
                                    }
                                    ArkRemainingExitTransactionsCard(
                                        snapshot = remainingExitTransactions,
                                        expansionKey = arkState.walletId ?: "",
                                        expanded = showRemainingExits,
                                        onExpandedChange = { expanded ->
                                            showRemainingExits = expanded
                                            if (!expanded) onClearRemainingExitTransactions()
                                        },
                                        onReload = { onLoadRemainingExitTransactions(pendingExitIds.toList()) },
                                    )
                                    if (showProgressWithClaim || hasClaimable) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                    }
                                }
                                if (hasClaimable) {
                                    Text(
                                        text = stringResource(R.string.ark_exit_claim),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text =
                                            stringResource(
                                                R.string.ark_exit_claimable_format,
                                                arkState.claimableExitVtxos.size,
                                                if (privacyMode) {
                                                    ARK_HIDDEN_AMOUNT
                                                } else {
                                                    formatArkAmount(
                                                        arkState.claimableExitVtxos.sumOf { it.amountSats },
                                                        useSats,
                                                    )
                                                },
                                            ),
                                        color = SuccessGreen,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    val claimAddressError =
                                        when {
                                            claimAddress.isBlank() -> null
                                            !ArkUnilateralExitPolicy.isUsableBitcoinClaimAddress(claimAddress) ->
                                                stringResource(R.string.loc_9f80cab8)
                                            else -> null
                                        }
                                    IbisTextField(
                                        value = claimAddress,
                                        onValueChange = { claimAddress = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        isError = claimAddressError != null,
                                        supportingText =
                                            claimAddressError?.let {
                                                {
                                                    Text(it, color = ErrorRed)
                                                }
                                            },
                                        title = stringResource(R.string.ark_exit_destination_hint),
                                        shape = RoundedCornerShape(8.dp),
                                        colors =
                                            OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ArkRust,
                                                unfocusedBorderColor = BorderColor,
                                                cursorColor = ArkRust,
                                            ),
                                    )
                                    IbisTextField(
                                        value = claimFeeRateText,
                                        onValueChange = {
                                            claimFeeRateText = it.filter(Char::isDigit).take(3)
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        title = stringResource(R.string.ark_exit_claim_fee_rate_hint),
                                        shape = RoundedCornerShape(8.dp),
                                        colors =
                                            OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = ArkRust,
                                                unfocusedBorderColor = BorderColor,
                                                cursorColor = ArkRust,
                                            ),
                                    )
                                    IbisPrimaryButton(
                                        onClick = {
                                            if (lifecycleState is ArkLifecycleState.InProgress) return@IbisPrimaryButton
                                            onReset()
                                            showClaimReview = true
                                            onPrepareClaim(
                                                claimAddress.trim(),
                                                arkState.claimableExitVtxos.map { it.vtxoId },
                                                claimFeeRateText.toLongOrNull(),
                                            )
                                        },
                                        enabled =
                                            canQuoteClaim &&
                                                claimAddressError == null &&
                                                !exitBusy,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        accentColor = ArkRust,
                                    ) {
                                        Text(stringResource(R.string.ark_exit_claim_quote))
                                    }
                                }
                            }

                            else -> Unit
                        }
                        if ((!hasPending && !hasClaimable) || spendableIds.isNotEmpty()) {
                                if (spendableIds.isEmpty()) {
                                    Text(stringResource(R.string.ark_exit_no_outputs), color = TextSecondary)
                                } else {
                                    val pendingExitRefreshIds = arkState.pendingRefreshVtxoIds.toSet()
                                    val pendingBoardExitIds = arkState.pendingBoardVtxoIds.toSet()
                                    arkState.vtxos.forEach { vtxo ->
                                        // Round-locked outputs cannot be exit-selected.
                                        val isPendingRefreshExit = vtxo.id in pendingExitRefreshIds
                                        val isPendingBoardExit = vtxo.id in pendingBoardExitIds
                                        ArkVtxoSelectRow(
                                            amountLabel =
                                                if (privacyMode) {
                                                    ARK_HIDDEN_AMOUNT
                                                } else {
                                                    formatArkAmount(vtxo.amountSats, useSats)
                                                },
                                            expiryLabel =
                                                arkVtxoExpiryLabel(vtxo, arkState.chainTipHeight),
                                            selected = selectedExit.contains(vtxo.id),
                                            state = vtxo.state,
                                            pendingRefresh = isPendingRefreshExit,
                                            pendingRefreshLabel =
                                                if (isPendingRefreshExit) {
                                                    arkState.pendingRefreshScheduledHeight?.let { height ->
                                                        stringResource(
                                                            R.string.ark_refresh_vtxo_pending_scheduled,
                                                            height,
                                                        )
                                                    } ?: stringResource(R.string.ark_refresh_vtxo_pending_round)
                                                } else {
                                                    null
                                                },
                                            lockedLabel =
                                                if (isPendingBoardExit) {
                                                    stringResource(R.string.ark_vtxo_state_boarding_pending)
                                                } else {
                                                    null
                                                },
                                            onToggle = {
                                                if (isPendingRefreshExit || isPendingBoardExit) {
                                                    return@ArkVtxoSelectRow
                                                }
                                                selectedExit =
                                                    if (selectedExit.contains(vtxo.id)) {
                                                        selectedExit - vtxo.id
                                                    } else {
                                                        selectedExit + vtxo.id
                                                    }
                                            },
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    IbisPrimaryButton(
                                        onClick = {
                                            pendingExitConfirm =
                                                selectedExit.intersect(spendableIds.toSet()).toList() to false
                                        },
                                        enabled = canStartSelected && !exitBusy,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        accentColor = ArkRust,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ark_exit_start),
                                            maxLines = 1,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { pendingExitConfirm = emptyList<String>() to true },
                                        enabled = canStartEntire && !exitBusy,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(8.dp),
                                        border =
                                            BorderStroke(
                                                1.dp,
                                                if (canStartEntire) ErrorRed else BorderColor,
                                            ),
                                        colors =
                                            ButtonDefaults.outlinedButtonColors(
                                                contentColor = ErrorRed,
                                                disabledContentColor = TextSecondary,
                                            ),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.ark_exit_start_all),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            ArkPresignedExitPlanCard(
                                plan = presignedExitPlan,
                                stale =
                                    presignedExitPlan?.isStale(
                                        arkState.chainTipHeight,
                                        (spendableIds + pendingExitIds).toSet(),
                                    ) == true,
                                targets = selectedExit.intersect(spendableIds.toSet()).toList(),
                                spendableIds = spendableIds,
                                pendingExitIds = pendingExitIds.toList(),
                                enabled = !exitBusy && !unilateralExitUnavailable,
                                privacyMode = privacyMode,
                                useSats = useSats,
                                dateFormat = dateFormat,
                                onPresign = onPresignExitPlan,
                                onExport = { presignExportLauncher.launch(presignPlanExportName) },
                                onCopy = onCopyPresignedExitPlan,
                                onClear = onClearPresignedExitPlan,
                            )
                    }
                }
            }

            ArkManageTab.BACKUP -> {
                val transferBusy = dbTransferInProgress != null
                val dbBusy =
                    transferBusy ||
                        lifecycleState is ArkLifecycleState.InProgress ||
                        lifecycleState is ArkLifecycleState.Loading ||
                        arkState.isConnecting ||
                        arkState.isSyncing
                val transferStatusText =
                    when (dbTransferInProgress) {
                        ArkDbTransferProgress.EXPORTING ->
                            stringResource(R.string.ark_db_export_progress)
                        ArkDbTransferProgress.IMPORTING ->
                            stringResource(R.string.ark_db_import_progress)
                        ArkDbTransferProgress.RESTORING ->
                            stringResource(R.string.ark_db_restore_progress)
                        ArkDbTransferProgress.RESCANNING,
                        null,
                        -> null
                    }
                val autoBackupArmed =
                    autoDbBackupEnabled && !autoDbBackupFolderUri.isNullOrBlank()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.ark_db_backup_title),
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (!autoBackupArmed) {
                            Text(
                                text = stringResource(R.string.ark_db_backup_warning),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorRed,
                            )
                        }
                        Text(
                            text = stringResource(R.string.ark_db_backup_encrypted_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        if (transferStatusText != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = ArkRust,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = transferStatusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ArkRust,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IbisButton(
                                onClick = {
                                    mainActivity?.skipNextBackgroundLockForActivityResult()
                                    exportLauncher.launch(suggestedExportName)
                                },
                                enabled = arkState.isInitialized && !dbBusy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.ark_db_export_action),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                            }
                            IbisButton(
                                onClick = {
                                    mainActivity?.skipNextBackgroundLockForActivityResult()
                                    importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                                },
                                enabled = arkState.isInitialized && !dbBusy,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.ark_db_import_action),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
Column(
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.ark_db_auto_backup_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = stringResource(R.string.ark_db_auto_backup_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                )
                            }
                            SquareToggle(
                                checked = autoDbBackupEnabled,
                                onCheckedChange = onAutoDbBackupEnabledChange,
                                checkedColor = ArkRust,
                            )
                        }
                        if (autoDbBackupEnabled) {
                            when {
                                autoDbBackupFolderUri.isNullOrBlank() -> {
                                    Text(
                                        text = stringResource(R.string.ark_db_auto_backup_folder_unset),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ArkRust,
                                    )
                                }
                                showDirectoryLinkedToast -> {
                                    Text(
                                        text = stringResource(R.string.ark_db_auto_backup_folder_set),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SuccessGreen,
                                    )
                                }
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = DarkSurface),
                                border = BorderStroke(1.dp, BorderColor.copy(alpha = 0.6f)),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ark_db_auto_backup_latest_title),
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    if (latestBackup != null && latestBackupTime != null) {
                                        ArkBackupDetailRow(
                                            label = stringResource(R.string.ark_db_auto_backup_detail_when),
                                            value = latestBackupTime,
                                        )
                                        ArkBackupDetailRow(
                                            label = stringResource(R.string.ark_db_auto_backup_detail_files),
                                            value =
                                                latestBackup.fileName.ifBlank {
                                                    stringResource(R.string.ark_db_auto_backup_detail_files_latest)
                                                },
                                            monospace = true,
                                        )
                                        latestBackupSizeLabel?.let { sizeLabel ->
                                            ArkBackupDetailRow(
                                                label = stringResource(R.string.ark_db_auto_backup_detail_size),
                                                value = sizeLabel,
                                            )
                                        }
                                        ArkBackupDetailRow(
                                            label = stringResource(R.string.ark_db_auto_backup_detail_kept),
                                            value = stringResource(R.string.ark_db_auto_backup_detail_kept_format),
                                        )
                                        ArkBackupDetailRow(
                                            label = stringResource(R.string.ark_db_auto_backup_detail_location),
                                            value =
                                                autoDbBackupFolderPath
                                                    ?: autoDbBackupFolderUri
                                                    ?: stringResource(R.string.ark_db_auto_backup_location_external),
                                            monospace = true,
                                        )
                                    } else if (autoDbBackupFolderUri.isNullOrBlank()) {
                                        Text(
                                            text = stringResource(R.string.ark_db_auto_backup_folder_required),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextTertiary,
                                        )
                                    } else if (autoDbBackupLoading) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                color = ArkRust,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.ark_lifecycle_working),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary,
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = stringResource(R.string.ark_db_auto_backup_last_never),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextTertiary,
                                        )
                                    }
                                }
                            }
                            IbisButton(
                                onClick = {
                                    mainActivity?.skipNextBackgroundLockForActivityResult()
                                    onPickAutoDbBackupFolder()
                                },
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.ark_db_auto_backup_folder_pick),
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    var wasRecoveringOnchain by remember { mutableStateOf(false) }
    LaunchedEffect(isRecoveringOnchain) {
        if (wasRecoveringOnchain && !isRecoveringOnchain) {
            recoverRequest = null
        }
        wasRecoveringOnchain = isRecoveringOnchain
    }
    if (recoverRequest != null || isRecoveringOnchain) {
        val request = recoverRequest
        val selectedIds = request?.selectedOutpoints
        val isSelectedScope = !selectedIds.isNullOrEmpty()
        val dest = recoverDestinationAddress?.trim().orEmpty()
        val hasDest = dest.isNotBlank()
        IbisConfirmDialog(
            onDismissRequest = {
                if (!isRecoveringOnchain) recoverRequest = null
            },
            title = stringResource(R.string.ark_boarding_recover_dialog_title),
            message =
                stringResource(
                    if (isSelectedScope) {
                        R.string.ark_boarding_recover_dialog_body
                    } else {
                        R.string.ark_boarding_recover_all_dialog_body
                    },
                ),
            confirmText =
                if (isRecoveringOnchain) {
                    stringResource(R.string.ark_boarding_recover_dialog_working)
                } else {
                    stringResource(R.string.ark_boarding_recover_dialog_confirm)
                },
            confirmEnabled = hasDest && !isRecoveringOnchain,
            confirmColor = ArkRust,
            dismissEnabled = !isRecoveringOnchain,
            onConfirm = {
                if (isSelectedScope) {
                    onRecoverSelectedOnchain(selectedIds.orEmpty())
                } else {
                    onRecoverOnchain()
                }
            },
            onDismissAction = {
                if (!isRecoveringOnchain) recoverRequest = null
            },
            body = {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.ark_boarding_recover_dialog_address_label),
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text =
                        when {
                            privacyMode && hasDest -> "****"
                            hasDest -> dest
                            else -> stringResource(R.string.ark_boarding_recover_dialog_no_address)
                        },
                    color = if (hasDest) TextPrimary else WarningYellow,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = if (hasDest) FontFamily.Monospace else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
    if (showDiscardClaimConfirm) {
        IbisConfirmDialog(
            onDismissRequest = { showDiscardClaimConfirm = false },
            title = stringResource(R.string.ark_claim_discard_title),
            message = stringResource(R.string.ark_claim_discard_body),
            confirmText = stringResource(R.string.ark_claim_discard_saved),
            confirmColor = ErrorRed,
            dismissText = stringResource(R.string.loc_d2c0aec0),
            onConfirm = {
                showDiscardClaimConfirm = false
                onDiscardPendingClaim()
            },
            onDismissAction = { showDiscardClaimConfirm = false },
        )
    }
    if (showRebuildConfirm) {
        IbisConfirmDialog(
            onDismissRequest = { showRebuildConfirm = false },
            title = stringResource(R.string.ark_rebuild_session_confirm_title),
            message = stringResource(R.string.ark_rebuild_session_confirm_body),
            confirmText = stringResource(R.string.ark_rebuild_session_action),
            confirmColor = WarningYellow,
            dismissText = stringResource(R.string.loc_51bac044),
            onConfirm = {
                showRebuildConfirm = false
                onRebuildSession()
            },
            onDismissAction = { showRebuildConfirm = false },
        )
    }
}

/** Pending "recover to L1" request - null ids = all deposits, a list = selected. */
private data class ArkRecoverRequest(
    val selectedOutpoints: List<String>?,
)

enum class ArkManageTab {
    BOARDING,
    REFRESH,
    EXIT,
    BACKUP,
}

@Composable
private fun ArkManageTabBar(
    current: ArkManageTab,
    boardingLabel: String,
    refreshLabel: String,
    exitLabel: String,
    backupLabel: String,
    onSelect: (ArkManageTab) -> Unit,
) {
    val tabs =
        listOf(
            ArkManageTab.BOARDING to boardingLabel,
            ArkManageTab.REFRESH to refreshLabel,
            ArkManageTab.EXIT to exitLabel,
            ArkManageTab.BACKUP to backupLabel,
        )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DarkSurface)
                .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tabs.forEach { (tab, label) ->
            val selected = tab == current
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) ArkRust.copy(alpha = 0.2f) else DarkSurface)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) ArkRust else TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Refresh quote + confirm as a modal popup (not an expanding card under the list).
 * Loading / in-progress spinner also lives here and on the Manual refresh button.
 */
@Composable
private fun ArkRefreshReviewDialog(
    state: ArkLifecycleState,
    useSats: Boolean,
    chainTipHeight: Int?,
    roundIntervalSecs: Long? = null,
    onExecuteRefresh: (useScheduled: Boolean) -> Unit,
    onClose: () -> Unit,
    onReset: () -> Unit,
) {
    if (state is ArkLifecycleState.Idle) return
    val preview = state as? ArkLifecycleState.RefreshPreview
    val pending = state as? ArkLifecycleState.RefreshPending
    val terminal = state is ArkLifecycleState.Completed || state is ArkLifecycleState.Error
    // Before the native call returns, nothing is registered with the ASP yet.
    // Show the working state instead of claiming the refresh was submitted. The
    // user may still dismiss - the submission continues in the repository.
    val submitting = pending?.submitting == true
    val isBusy = state is ArkLifecycleState.Loading || state is ArkLifecycleState.InProgress
    // Mode choice resets per preview; scheduled is the default only when its
    // quote actually landed. An unavailable scheduled fee falls back to the
    // next-round quote the repository can execute.
    var useScheduledMode by remember(
        preview?.vtxoIds,
        preview?.scheduledHeight,
    ) {
        // Capture the availability at first composition only - a late-arriving
        // scheduled quote must not override a mode the user already selected.
        mutableStateOf(preview?.scheduledHeight != null && preview.scheduledFeeSats != null)
    }
    val selectedFeeSats =
        if (useScheduledMode) preview?.scheduledFeeSats else preview?.feeSats
    IbisConfirmDialog(
        onDismissRequest = {
            if (!isBusy) {
                if (preview != null) onReset()
                onClose()
            }
        },
        title = stringResource(R.string.ark_refresh_quote),
        confirmText =
            stringResource(
                if (pending != null || terminal) R.string.loc_d2c0aec0 else R.string.ark_refresh_confirm,
            ),
        confirmEnabled =
            (pending != null || terminal || (preview != null && selectedFeeSats != null)) &&
                !isBusy,
        confirmColor = ArkRust,
        dismissText = stringResource(R.string.loc_51bac044),
        dismissEnabled = !isBusy,
        showDismissButton = !isBusy && preview != null,
        onDismissAction = {
            if (preview != null) onReset()
            onClose()
        },
        maxWidth = 720.dp,
        titleStyle = MaterialTheme.typography.titleLarge,
        actionTextStyle = MaterialTheme.typography.bodyLarge,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = !isBusy,
                dismissOnClickOutside = !isBusy,
            ),
        onConfirm = {
            when {
                preview != null -> onExecuteRefresh(useScheduledMode)
                pending != null || terminal -> {
                    if (terminal) onReset()
                    onClose()
                }
            }
        },
        body = {
            if (isBusy || submitting) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = ArkRust,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = stringResource(R.string.ark_refresh_working_body),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            } else if (preview != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val scheduledHeight = preview.scheduledHeight
                    if (scheduledHeight != null) {
                        Text(
                            text = stringResource(R.string.ark_refresh_review_mode),
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        ArkRefreshModeDropdown(
                            useScheduled = useScheduledMode,
                            scheduledHeight = scheduledHeight,
                            onModeChange = { useScheduledMode = it },
                        )
                    }
                    ArkExitReviewRow(
                        label = stringResource(R.string.ark_exit_review_count),
                        value = preview.vtxoIds.size.toString(),
                    )
                    if (scheduledHeight != null && useScheduledMode) {
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_refresh_review_block),
                            value = scheduledHeight.toString(),
                        )
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_refresh_review_fee),
                            value =
                                preview.scheduledFeeSats?.let { formatArkAmount(it, useSats) }
                                    ?: stringResource(R.string.ark_exit_fee_unavailable),
                        )
                    } else {
                        if (scheduledHeight == null) {
                            ArkExitReviewRow(
                                label = stringResource(R.string.ark_refresh_review_mode),
                                value = stringResource(R.string.ark_refresh_mode_next_round),
                            )
                        }
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_refresh_review_fee),
                            value =
                                preview.feeSats?.let { formatArkAmount(it, useSats) }
                                    ?: stringResource(R.string.ark_exit_fee_unavailable),
                        )
                        Text(
                            text =
                                roundIntervalSecs?.takeIf { it > 0L }?.let { secs ->
                                    val minutes = ((secs + 30L) / 60L).coerceAtLeast(1L)
                                    stringResource(
                                        R.string.ark_refresh_next_round_interval_format,
                                        minutes,
                                    )
                                }
                                    ?: stringResource(R.string.ark_refresh_next_round_note),
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            } else if (pending != null) {
                val pendingCount = pending.vtxoIds.size.coerceAtLeast(1)
                val scheduled = pending.scheduledHeight
                val blocksToScheduled =
                    if (scheduled != null && chainTipHeight != null) {
                        (scheduled - chainTipHeight).coerceAtLeast(0)
                    } else {
                        null
                    }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text =
                            stringResource(
                                if (scheduled != null) {
                                    R.string.ark_refresh_scheduled_title
                                } else {
                                    R.string.ark_refresh_submitted_title
                                },
                            ),
                        color = SuccessGreen,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text =
                            when {
                                scheduled != null && blocksToScheduled != null ->
                                    pluralStringResource(
                                        R.plurals.ark_refresh_pending_dialog_scheduled,
                                        pendingCount,
                                        pendingCount,
                                        scheduled,
                                        blocksToScheduled,
                                    )
                                scheduled != null ->
                                    stringResource(R.string.ark_refresh_scheduled_body, scheduled)
                                else ->
                                    pluralStringResource(
                                        R.plurals.ark_refresh_pending_dialog_round,
                                        pendingCount,
                                        pendingCount,
                                    )
                            },
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (chainTipHeight != null) {
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_refresh_review_tip),
                            value = chainTipHeight.toString(),
                        )
                    }
                    if (scheduled != null) {
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_refresh_review_block),
                            value = scheduled.toString(),
                        )
                    }
                    ArkExitReviewRow(
                        label = stringResource(R.string.ark_refresh_review_outputs),
                        value = pendingCount.toString(),
                    )
                }
            } else if (state is ArkLifecycleState.Completed) {
                Text(stringResource(R.string.ark_refresh_completed), color = SuccessGreen)
            } else if (state is ArkLifecycleState.Error) {
                Text(state.message, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArkRefreshModeDropdown(
    useScheduled: Boolean,
    scheduledHeight: Int,
    onModeChange: (Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val nextRoundLabel = stringResource(R.string.ark_refresh_mode_next_round)
    val scheduledLabel = stringResource(R.string.ark_refresh_mode_scheduled)
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        CompactDropdownField(
            value = if (useScheduled) scheduledLabel else nextRoundLabel,
            expanded = expanded,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier =
                Modifier
                    .exposedDropdownSize(true)
                    .background(DarkSurface),
        ) {
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = nextRoundLabel,
                        subtitle = "",
                        selected = !useScheduled,
                    )
                },
                onClick = {
                    onModeChange(false)
                    expanded = false
                },
                leadingIcon = {
                    if (!useScheduled) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = BitcoinOrange,
                        )
                    }
                },
            )
            IbisDropdownMenuItem(
                text = {
                    DropdownOptionText(
                        title = scheduledLabel,
                        subtitle = scheduledHeight.toString(),
                        selected = useScheduled,
                    )
                },
                onClick = {
                    onModeChange(true)
                    expanded = false
                },
                leadingIcon = {
                    if (useScheduled) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.common_selected),
                            tint = BitcoinOrange,
                        )
                    }
                },
                twoLine = true,
            )
        }
    }
}

@Composable
private fun ArkExitStartReviewDialog(
    vtxoCount: Int,
    amountSats: Long,
    estimatedFeeSats: Long?,
    emergencyFeeQuote: ArkEmergencyExitFeeQuote? = null,
    confirmedFeeBalanceSats: Long,
    maxExitDepth: Int,
    exitDeltaBlocks: Int?,
    privacyMode: Boolean,
    useSats: Boolean,
    requireBackupAck: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var backupAck by remember(vtxoCount, amountSats) { mutableStateOf(false) }
    // Must stay identical to the repository start gate - prefer Bark's
    // authoritative broadcast leg (a fee-margin funding target since bark
    // 0.8.0) and fall back to the manual 2x-weight estimate. Showing less than
    // the gate enforces lets the user confirm a start that then fails for
    // funds. Fail-open when both are unknown; no dust padding.
    // "Overhead required" shows this value; broadcast + claim are the real legs.
    val authoritativeBroadcastSats =
        emergencyFeeQuote?.takeIf { !it.isQuoting }?.broadcastFeeSats
    val gateFeeSats =
        authoritativeBroadcastSats ?: estimatedFeeSats
    val startShortfall =
        gateFeeSats
            ?.minus(confirmedFeeBalanceSats)
            ?.coerceAtLeast(0L)
    // Authoritative Bark quote (bark-ffi 0.23+) - blocks start when Bark reports
    // the broadcast leg unfundable from confirmed on-chain funds.
    val authoritativeBlocked =
        ArkUnilateralExitPolicy.isEmergencyExitBlockedByQuote(emergencyFeeQuote, confirmedFeeBalanceSats)
    val feeBlocked = (startShortfall != null && startShortfall > 0L) || authoritativeBlocked
    // Row color matches the numbers shown, so it stays in sync with the gate.
    val feeFundsInsufficient = feeBlocked
    IbisConfirmDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.ark_exit_review_title),
        confirmText = stringResource(R.string.ark_exit_confirm_action),
        confirmColor = ErrorRed,
        dismissText = stringResource(R.string.loc_d2c0aec0),
        maxWidth = 720.dp,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        confirmEnabled =
            vtxoCount > 0 &&
                (!requireBackupAck || backupAck) &&
                !feeBlocked,
        onConfirm = onConfirm,
        onDismissAction = onDismiss,
        body = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (requireBackupAck) {
                    Text(
                        text = stringResource(R.string.ark_exit_backup_ack_warning),
                        color = ErrorRed,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { backupAck = !backupAck }
                                .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = backupAck,
                            onCheckedChange = { backupAck = it },
                            colors =
                                CheckboxDefaults.colors(
                                    checkedColor = ErrorRed,
                                    uncheckedColor = TextSecondary,
                                ),
                        )
                        Text(
                            text = stringResource(R.string.ark_exit_backup_ack_check),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                    }
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                ) {
                    Column(
                        modifier = Modifier.padding(IbisSpacing.RowStandard),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_exit_review_funds),
                            value = if (privacyMode) ARK_HIDDEN_AMOUNT else formatArkAmount(amountSats, useSats),
                            large = true,
                        )
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_exit_review_count),
                            value = vtxoCount.toString(),
                            large = true,
                        )
                        ArkUnilateralExitPolicy.estimateExitCompletionBlocks(
                            maxExitDepth = maxExitDepth,
                            exitDeltaBlocks = exitDeltaBlocks,
                        )?.let { etaBlocks ->
                            ArkExitReviewRow(
                                label = stringResource(R.string.ark_exit_review_eta),
                                value = pluralStringResource(
                                    R.plurals.ark_exit_eta_blocks_format,
                                    etaBlocks,
                                    etaBlocks,
                                ),
                                large = true,
                            )
                        }
                        HorizontalDivider(color = BorderColor.copy(alpha = 0.45f))
                        if (emergencyFeeQuote?.isQuoting == true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = ArkRust,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.ark_exit_fee_calculating),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ArkRust,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        } else {
                            emergencyFeeQuote?.let { quote ->
                                // Broadcast leg - paid now from confirmed on-chain
                                // funds. The claim leg is listed separately below
                                // because it is deducted from the recovered amount.
                                val feeFundsTotal =
                                    quote.broadcastFeeSats ?: quote.totalFeeSats
                                if (feeFundsTotal != null) {
                                    ArkExitReviewRow(
                                        label = stringResource(R.string.ark_exit_review_total_fee),
                                        value =
                                            if (privacyMode) {
                                                ARK_HIDDEN_AMOUNT
                                            } else {
                                                formatArkAmount(feeFundsTotal, useSats = true)
                                            },
                                        large = true,
                                    )
                                }
                                // Claim leg (deducted from proceeds later) - shown so
                                // broadcast + claim visibly make the total cost.
                                quote.claimFeeSats?.let { claim ->
                                    ArkExitReviewRow(
                                        label = stringResource(R.string.ark_exit_review_claim_fee),
                                        value =
                                            if (privacyMode) {
                                                ARK_HIDDEN_AMOUNT
                                            } else {
                                                formatArkAmount(claim, useSats = true)
                                            },
                                        large = true,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BorderColor.copy(alpha = 0.45f))
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_exit_review_total_estimate),
                            value =
                                if (privacyMode) {
                                    ARK_HIDDEN_AMOUNT
                                } else {
                                    gateFeeSats?.let { formatArkAmount(it, useSats = true) }
                                        ?: stringResource(R.string.ark_exit_fee_unavailable)
                                },
                            large = true,
                        )
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_exit_review_available),
                            value =
                                if (privacyMode) {
                                    ARK_HIDDEN_AMOUNT
                                } else {
                                    formatArkAmount(confirmedFeeBalanceSats, useSats = true)
                                },
                            valueColor = if (feeFundsInsufficient) ErrorRed else TextPrimary,
                            large = true,
                        )
                    }
                }
                if (feeBlocked) {
                    Text(
                        text = stringResource(R.string.ark_exit_fee_requirement_note),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    text = stringResource(R.string.ark_exit_review_irreversible),
                    color = ErrorRed,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
    )
}

@Composable
private fun ArkExitProgressReviewDialog(
    state: ArkLifecycleState,
    estimatedFeeSats: Long?,
    confirmedFeeBalanceSats: Long,
    emergencyFeeQuote: ArkEmergencyExitFeeQuote? = null,
    privacyMode: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // No dust padding - confirmed >= estimated fee is sufficient; a sub-dust
    // remainder is absorbed into the fee instead of a change output.
    // Mirror the start dialog - an authoritative unfundable quote also blocks
    // Push so confirm-then-error becomes a disabled button with explanation.
    val requiredFunds = emergencyFeeQuote?.takeIf { !it.isQuoting }?.broadcastFeeSats
    val shortfall = requiredFunds?.minus(confirmedFeeBalanceSats)?.coerceAtLeast(0L)
    val authoritativeBlocked =
        ArkUnilateralExitPolicy.isEmergencyExitBlockedByQuote(emergencyFeeQuote, confirmedFeeBalanceSats)
    val feeBlocked = (requiredFunds != null && (shortfall ?: 0L) > 0L) || authoritativeBlocked
    val error = state as? ArkLifecycleState.Error
    val busy = state is ArkLifecycleState.InProgress
    IbisConfirmDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = stringResource(R.string.ark_exit_broadcast_review_title),
        confirmText = stringResource(R.string.ark_exit_broadcast_action),
        confirmEnabled = !busy && !feeBlocked,
        confirmColor = ArkRust,
        dismissText = stringResource(R.string.loc_d2c0aec0),
        dismissEnabled = !busy,
        showDismissButton = !busy,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = !busy,
                dismissOnClickOutside = !busy,
            ),
        onConfirm = onConfirm,
        onDismissAction = onDismiss,
        body = {
            if (busy) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = ArkRust,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ark_exit_broadcasting), color = TextSecondary)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ArkExitFeeReview(
                        estimatedFeeSats = requiredFunds ?: estimatedFeeSats,
                        confirmedFeeBalanceSats = confirmedFeeBalanceSats,
                        privacyMode = privacyMode,
                    )
                    if (feeBlocked) {
                        Text(
                            text = stringResource(R.string.ark_exit_fee_requirement_note),
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    error?.let {
                        Text(text = it.message, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
    )
}

@Composable
private fun ArkExitFeeRows(
    estimatedFeeSats: Long?,
    confirmedFeeBalanceSats: Long,
    privacyMode: Boolean = false,
) {
    // "Fee funds needed" equals the estimated fee (no dust padding).
    val requiredFunds = estimatedFeeSats
    ArkExitReviewRow(
        label = stringResource(R.string.ark_exit_review_fee),
        value =
            if (privacyMode) "****" else estimatedFeeSats?.let { formatArkAmount(it, useSats = true) }
                ?: stringResource(R.string.ark_exit_fee_unavailable),
    )
    ArkExitReviewRow(
        label = stringResource(R.string.ark_exit_review_required),
        value =
            if (privacyMode) "****" else requiredFunds?.let { formatArkAmount(it, useSats = true) }
                ?: stringResource(R.string.ark_exit_fee_unavailable),
    )
    ArkExitReviewRow(
        label = stringResource(R.string.ark_exit_review_available),
        value = if (privacyMode) "****" else formatArkAmount(confirmedFeeBalanceSats, useSats = true),
    )
}

@Composable
private fun ArkExitFeeReview(
    estimatedFeeSats: Long?,
    confirmedFeeBalanceSats: Long,
    privacyMode: Boolean = false,
) {
    ArkExitFeeRows(
        estimatedFeeSats = estimatedFeeSats,
        confirmedFeeBalanceSats = confirmedFeeBalanceSats,
        privacyMode = privacyMode,
    )
    Text(
        text = stringResource(R.string.ark_exit_fee_requirement_note),
        color = TextSecondary,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun ArkExitReviewRow(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    large: Boolean = false,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            color = TextSecondary,
            style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            color = valueColor,
            style = if (large) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ArkExitClaimReviewDialog(
    state: ArkLifecycleState,
    useSats: Boolean,
    privacyMode: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val preview = state as? ArkLifecycleState.ClaimPreview
    val busy = state is ArkLifecycleState.Loading || state is ArkLifecycleState.InProgress
    val terminal = state is ArkLifecycleState.Error || state is ArkLifecycleState.Completed
    IbisConfirmDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = stringResource(R.string.ark_exit_claim_review_title),
        confirmText =
            stringResource(
                if (terminal) R.string.loc_d2c0aec0 else R.string.ark_exit_claim_confirm,
            ),
        confirmEnabled = !busy && (preview != null || terminal),
        confirmColor = ArkRust,
        showDismissButton = !busy && !terminal,
        onConfirm = if (terminal) onDismiss else onConfirm,
        onDismissAction = onDismiss,
        body = {
            when {
                busy -> {
                    CircularProgressIndicator(color = ArkRust, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                preview != null -> {
                    preview.claimAmountSats?.let { amount ->
                        ArkExitReviewRow(
                            label = stringResource(R.string.ark_exit_review_funds),
                            value = if (privacyMode) ARK_HIDDEN_AMOUNT else
                                formatArkAmount((amount - preview.feeSats).coerceAtLeast(0L), useSats),
                        )
                    }
                    ArkExitReviewRow(
                        label = stringResource(R.string.ark_exit_review_fee),
                        value = if (privacyMode) "****" else formatArkAmount(preview.feeSats, useSats),
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.balance_fee_rate_format,
                                preview.feeRateSatPerVb.toString(),
                            ),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(preview.destinationAddress, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                state is ArkLifecycleState.Error -> {
                    Text(state.message, color = ErrorRed, style = MaterialTheme.typography.bodyMedium)
                }
                state is ArkLifecycleState.Completed -> {
                    Text(stringResource(R.string.ark_lifecycle_complete), color = SuccessGreen)
                }
            }
        },
    )
}

@Composable
private fun ArkRemainingExitTransactionsCard(
    snapshot: ArkRemainingExitTransactions?,
    expansionKey: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onReload: () -> Unit,
) {
    val context = LocalContext.current
    var copiedTxid by remember(expansionKey) { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedTxid) {
        if (copiedTxid != null) {
            kotlinx.coroutines.delay(COPY_FEEDBACK_MS.milliseconds)
            copiedTxid = null
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onExpandedChange(!expanded) }) {
                Text(
                    text = stringResource(R.string.ark_exit_remaining_title),
                    color = ArkRust,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (expanded) {
                IconButton(
                    onClick = onReload,
                    enabled = snapshot?.isLoading != true,
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.ark_exit_remaining_reload),
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        if (expanded) {
            Text(
                text = stringResource(R.string.ark_exit_remaining_hint),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            val current = snapshot
            val errorMessage = current?.error
            when {
                current == null -> Unit
                current.isLoading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CircularProgressIndicator(
                            color = ArkRust,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.ark_lifecycle_working),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                errorMessage != null -> {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
                current.pendingTxids.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.ark_exit_remaining_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = SuccessGreen,
                    )
                }
                else -> {
                    current.exits.filter { it.txids.isNotEmpty() }.forEach { exit ->
                        Text(
                            text =
                                stringResource(
                                    R.string.ark_exit_remaining_vtxo_format,
                                    shortenArkHexId(exit.vtxoId),
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = TextSecondary,
                        )
                        exit.txids.forEach { txid ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = shortenArkHexId(txid),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                IconButton(
                                    onClick = {
                                        val hex = current.txHexFor(txid) ?: return@IconButton
                                        SecureClipboard.copyAndScheduleClear(context, hex)
                                        copiedTxid = txid
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    val copied = copiedTxid == txid
                                    Icon(
                                        imageVector =
                                            if (copied) {
                                                Icons.Default.Check
                                            } else {
                                                Icons.Default.ContentCopy
                                            },
                                        contentDescription =
                                            stringResource(
                                                if (copied) {
                                                    R.string.ark_exit_remaining_copied
                                                } else {
                                                    R.string.ark_exit_remaining_copy
                                                },
                                            ),
                                        tint = if (copied) SuccessGreen else ArkRust,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArkPresignedExitPlanCard(
    plan: ArkPresignedExitPlan?,
    stale: Boolean,
    targets: List<String>,
    spendableIds: List<String>,
    pendingExitIds: List<String>,
    enabled: Boolean,
    privacyMode: Boolean,
    useSats: Boolean,
    dateFormat: String,
    onPresign: (List<String>) -> Unit,
    onExport: () -> Unit,
    onCopy: () -> String?,
    onClear: () -> Unit,
) {
    var expanded by rememberSaveable(plan?.generatedAtMs) { mutableStateOf(plan != null) }
    var copiedKey by remember(plan?.generatedAtMs) { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedKey) {
        if (copiedKey != null) {
            delay(COPY_FEEDBACK_MS.milliseconds)
            copiedKey = null
        }
    }
    val presignTargets = targets.ifEmpty { spendableIds }
    Column(modifier = Modifier.fillMaxWidth()) {
        ExpandableSectionHeader(
            text = stringResource(R.string.ark_exit_presign_title),
            expanded = expanded,
            onClick = { expanded = !expanded },
            content = {
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically(),
                    exit = shrinkVertically(),
                ) {
                    ArkPresignedExitPlanBody(
                        plan = plan,
                        stale = stale,
                        presignTargets = presignTargets,
                        pendingExitIds = pendingExitIds,
                        enabled = enabled,
                        privacyMode = privacyMode,
                        useSats = useSats,
                        dateFormat = dateFormat,
                        copiedKey = copiedKey,
                        onCopiedKeyChange = { copiedKey = it },
                        onPresign = onPresign,
                        onExport = onExport,
                        onCopy = onCopy,
                        onClear = onClear,
                    )
                }
            },
        )
    }
}

@Composable
private fun ArkPresignedExitPlanBody(
    plan: ArkPresignedExitPlan?,
    stale: Boolean,
    presignTargets: List<String>,
    pendingExitIds: List<String>,
    enabled: Boolean,
    privacyMode: Boolean,
    useSats: Boolean,
    dateFormat: String,
    copiedKey: String?,
    onCopiedKeyChange: (String) -> Unit,
    onPresign: (List<String>) -> Unit,
    onExport: () -> Unit,
    onCopy: () -> String?,
    onClear: () -> Unit,
) {
    val context = LocalContext.current
    val canPresign = enabled && presignTargets.isNotEmpty() && plan?.isSigning != true
    fun feeLabel(sats: Long): String =
        if (privacyMode) ARK_HIDDEN_AMOUNT else formatArkAmount(sats, useSats)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.ark_exit_presign_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.height(8.dp))

        val error = plan?.error
        when {
            plan?.isSigning == true -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(
                        color = ArkRust,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.ark_exit_presign_working),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
            error != null -> {
                Text(error, style = MaterialTheme.typography.bodyMedium, color = ErrorRed)
                Spacer(modifier = Modifier.height(8.dp))
                IbisPrimaryButton(
                    onClick = { onPresign(presignTargets) },
                    enabled = canPresign,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    accentColor = ArkRust,
                ) {
                    Text(stringResource(R.string.ark_exit_presign_retry))
                }
            }
            plan == null -> {
                IbisPrimaryButton(
                    onClick = { onPresign(presignTargets) },
                    enabled = canPresign,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    accentColor = ArkRust,
                ) {
                    Text(stringResource(R.string.ark_exit_presign_action))
                }
                if (pendingExitIds.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onPresign(pendingExitIds) },
                        enabled = enabled,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ArkRust),
                    ) {
                        Text(stringResource(R.string.ark_exit_presign_pending))
                    }
                }
            }
            else -> {
                Text(
                    text =
                        stringResource(
                            R.string.ark_exit_presign_meta,
                            formatFullTimestamp(plan.generatedAtMs, dateFormat),
                            plan.chainTipHeight?.toString() ?: "-",
                            plan.feeRateSatPerVb.toString(),
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                if (stale) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.ark_exit_presign_stale),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarningYellow,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                plan.exits.forEach { exit ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = shortenArkHexId(exit.vtxoId),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                when (exit.status) {
                                    ArkPresignedExitStatus.FULLY_SIGNED ->
                                        exit.totalFeeSats?.let { feeLabel(it) }
                                            ?: stringResource(R.string.ark_exit_presign_full)
                                    ArkPresignedExitStatus.PARTIALLY_SIGNED ->
                                        stringResource(
                                            R.string.ark_exit_presign_partial,
                                            exit.lastWave?.plus(1) ?: 0,
                                        )
                                    ArkPresignedExitStatus.UNSIGNED ->
                                        stringResource(R.string.ark_exit_presign_unsigned)
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color =
                                when (exit.status) {
                                    ArkPresignedExitStatus.FULLY_SIGNED -> SuccessGreen
                                    ArkPresignedExitStatus.PARTIALLY_SIGNED -> WarningYellow
                                    ArkPresignedExitStatus.UNSIGNED -> ErrorRed
                                },
                        )
                    }
                    if (exit.unsignedTxs.isNotEmpty()) {
                        Text(
                            text =
                                pluralStringResource(
                                    R.plurals.ark_exit_presign_unfunded_format,
                                    exit.unsignedTxs.size,
                                    exit.unsignedTxs.size,
                                ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextTertiary,
                        )
                    }
                }

                if (plan.packageCount == 0 && plan.waves.none { it.inMempool.isNotEmpty() }) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.ark_exit_presign_nothing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarningYellow,
                    )
                }

                plan.waves.forEach { wave ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.ark_exit_presign_wave, wave.index + 1),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ArkRust,
                        fontWeight = FontWeight.Medium,
                    )
                    wave.inMempool.forEach { tx ->
                        Text(
                            text = stringResource(R.string.ark_exit_presign_in_mempool, shortenArkHexId(tx.txid)),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            color = TextSecondary,
                        )
                    }
                    wave.packages.forEach { package_ ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        R.string.ark_exit_presign_package_format,
                                        shortenArkHexId(package_.vtxoId),
                                        feeLabel(package_.packageFeeSats),
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            IconButton(
                                onClick = {
                                    val payload =
                                        "[\"${package_.exit.txHex}\",\"${package_.childTxHex}\"]"
                                    SecureClipboard.copyAndScheduleClear(context, payload)
                                    onCopiedKeyChange(package_.childTxid)
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                val copied = copiedKey == package_.childTxid
                                Icon(
                                    imageVector =
                                        if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription =
                                        stringResource(
                                            if (copied) {
                                                R.string.ark_exit_remaining_copied
                                            } else {
                                                R.string.ark_exit_presign_copy_package
                                            },
                                        ),
                                    tint = if (copied) SuccessGreen else ArkRust,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                IbisPrimaryButton(
                    onClick = { onPresign(presignTargets) },
                    enabled = canPresign,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    accentColor = ArkRust,
                ) {
                    Text(stringResource(R.string.ark_exit_presign_regenerate))
                }
                if (pendingExitIds.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { onPresign(pendingExitIds) },
                        enabled = enabled && plan.isSigning.not(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ArkRust),
                    ) {
                        Text(stringResource(R.string.ark_exit_presign_pending))
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    if (plan.hasBroadcastableWork) {
                        TextButton(
                            onClick = {
                                onCopy()?.let {
                                    SecureClipboard.copyAndScheduleClear(context, it)
                                    onCopiedKeyChange("plan")
                                }
                            },
                        ) {
                            Text(
                                text =
                                    stringResource(
                                        if (copiedKey == "plan") {
                                            R.string.ark_exit_remaining_copied
                                        } else {
                                            R.string.ark_exit_presign_copy
                                        },
                                    ),
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        TextButton(onClick = onExport) {
                            Text(
                                text = stringResource(R.string.ark_exit_presign_export),
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = onClear) {
                        Text(
                            text = stringResource(R.string.ark_exit_presign_clear),
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.ark_exit_presign_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun ArkBackupDetailRow(
    label: String,
    value: String,
    monospace: Boolean = false,
    fullWidthValue: Boolean = false,
) {
    if (fullWidthValue) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                color = TextTertiary,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = value,
                color = TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                // Monospace only for paths/ids; otherwise inherit settings typeface.
                fontFamily = if (monospace) FontFamily.Monospace else null,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = label,
                color = TextTertiary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(end = 12.dp),
            )
            Text(
                text = value,
                color = TextPrimary,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = if (monospace) FontFamily.Monospace else null,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val DIRECTORY_LINKED_TOAST_MS = 2_500L

/** How long the copied checkmark stays before the copy icon returns. */
private const val COPY_FEEDBACK_MS = 2_000L

/** Collapsed refresh-list rows; pending-round outputs sort first so badges stay visible. */
private const val REFRESH_VTXO_COLLAPSED_COUNT = 4

private fun formatArkBackupSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}

/**
 * Compact path for snapshot Location row - ellipsize only the storage root prefix,
 * keep the full ending path (e.g. `…/Download/ark/ibis-ark-Wallet-abcd1234`).
 */
private fun shortenBackupLocationPath(path: String): String {
    val normalized = path.trim().replace('\\', '/').trimEnd('/')
    if (normalized.isEmpty()) return path
    val primaryRoot = "/storage/emulated/0"
    if (normalized == primaryRoot) return "…"
    if (normalized.startsWith("$primaryRoot/")) {
        return "…/" + normalized.removePrefix("$primaryRoot/")
    }
    val volumeRoot = Regex("^/storage/[A-Fa-f0-9]{4}-[A-Fa-f0-9]{4}").find(normalized)?.value
    if (volumeRoot != null) {
        if (normalized == volumeRoot) return "…"
        if (normalized.startsWith("$volumeRoot/")) {
            return "…/" + normalized.removePrefix("$volumeRoot/")
        }
    }
    return normalized
}

/**
 * Full human-readable tree directory for a SAF folder URI (best-effort).
 * Examples - `primary:Download/ark` → `/storage/emulated/0/Download/ark`
 *           `XXXX-YYYY:Photos/bk` → `/storage/XXXX-YYYY/Photos/bk`
 */
private fun resolveSafTreeDisplayPath(
    context: Context,
    uriString: String,
): String? {
    val treeUri = runCatching { uriString.toUri() }.getOrNull() ?: return null
    if (treeUri == Uri.EMPTY) return null
    val docId =
        runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return treeUri.toString().takeIf { it.isNotBlank() }
    val decoded = Uri.decode(docId).trim()
    if (decoded.isBlank()) return null
    val volume = decoded.substringBefore(':', missingDelimiterValue = "")
    val relative =
        decoded
            .substringAfter(':', missingDelimiterValue = decoded)
            .trim('/')
            .replace('\\', '/')
    if (relative.isBlank() && volume.isBlank()) return decoded
    val relativePath = relative.takeIf { it.isNotBlank() }
    return when {
        volume.equals("primary", ignoreCase = true) -> {
            val root = "/storage/emulated/0"
            if (relativePath == null) root else "$root/$relativePath"
        }
        volume.matches(Regex("^[A-Fa-f0-9]{4}-[A-Fa-f0-9]{4}$")) -> {
            val root = "/storage/$volume"
            if (relativePath == null) root else "$root/$relativePath"
        }
        volume.isNotBlank() && relativePath != null -> "$volume/$relativePath"
        relativePath != null -> relativePath
        volume.isNotBlank() -> volume
        else ->
            runCatching {
                val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                context.contentResolver
                    .query(
                        documentUri,
                        arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                        null,
                        null,
                        null,
                    )?.use { cursor ->
                        if (!cursor.moveToFirst()) return@use null
                        val idx =
                            cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        if (idx < 0) null else cursor.getString(idx)?.takeIf { it.isNotBlank() }
                    }
            }.getOrNull() ?: decoded
    }
}

@Composable
private fun arkVtxoExpiryLabel(
    vtxo: ArkVtxo,
    chainTipHeight: Int?,
): String {
    if (vtxo.expiryHeight <= 0) return ""
    val tip = chainTipHeight ?: return ""
    val remaining = (vtxo.expiryHeight - tip).coerceAtLeast(0)
    return if (remaining == 0) {
        stringResource(R.string.ark_vtxo_expiry_now_short)
    } else {
        pluralStringResource(
            R.plurals.ark_vtxo_expiry_blocks_short_format,
            remaining,
            remaining,
        )
    }
}

@Composable
private fun ArkBoardingTabContent(
    arkState: ArkWalletState,
    useSats: Boolean,
    privacyMode: Boolean,
    autoBoardEnabled: Boolean,
    onAutoBoardEnabledChange: (Boolean) -> Unit,
    onBoardAll: () -> Unit,
    onBoardAmount: (Long) -> Unit,
    /** null = recover everything confirmed; a list = recover only those outpoints. */
    onRequestRecover: (List<String>?) -> Unit,
    isBoarding: Boolean,
    isRecoveringOnchain: Boolean,
) {
    val minBoard = arkState.minBoardAmountSats?.takeIf { it > 0L }
    val utxos = arkState.onchainUtxos
    val confirmedTotal = arkState.onchainConfirmedSats.coerceAtLeast(0L)
    val exitBlocksBoard = arkState.hasPendingExits
    val displayUtxos =
        remember(utxos, arkState.onchainTotalSats, arkState.onchainPendingSats, confirmedTotal) {
            utxos.ifEmpty {
                // Balance known but Esplora list empty - synthetic row (incl. 0-conf pending).
                val pendingOnly = arkState.onchainPendingSats.coerceAtLeast(0L)
                val amount =
                    when {
                        confirmedTotal > 0L -> confirmedTotal
                        pendingOnly > 0L -> pendingOnly
                        else -> arkState.onchainTotalSats
                    }
                if (amount > 0L) {
                    listOf(
                        ArkOnchainUtxo(
                            txid = "",
                            vout = 0,
                            amountSats = amount,
                            confirmations = if (confirmedTotal > 0L) 1 else 0,
                            address = "",
                            isConfirmed = confirmedTotal > 0L,
                        ),
                    )
                } else {
                    emptyList()
                }
            }
        }
    // Selection mirrors the Refresh/Exit tabs - never pre-selected, pruned as the
    // set changes. Boarding sums the selection (Bark boards by amount, not outpoint).
    var selectedBoard by remember { mutableStateOf(setOf<String>()) }
    val selectableKeys =
        remember(displayUtxos) {
            displayUtxos
                .filter { it.isConfirmed }
                .map { "${it.txid}:${it.vout}" }
                .toSet()
        }
    LaunchedEffect(selectableKeys) {
        selectedBoard = selectedBoard.intersect(selectableKeys)
    }
    val selectedTotal =
        remember(displayUtxos, selectedBoard) {
            displayUtxos
                .filter { "${it.txid}:${it.vout}" in selectedBoard }
                .sumOf { it.amountSats }
                .coerceAtLeast(0L)
        }
    val canBoardSelected =
        !exitBlocksBoard &&
            !isBoarding &&
            selectedTotal > 0L &&
            minBoard != null &&
            selectedTotal >= minBoard
    val canBoardAll =
        !exitBlocksBoard &&
            !isBoarding &&
            confirmedTotal > 0L &&
            minBoard != null &&
            confirmedTotal >= minBoard
    val belowMinBlock = confirmedTotal > 0L && (minBoard == null || confirmedTotal < minBoard)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.ark_boarding_title),
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            if (exitBlocksBoard) {
                Text(
                    text = stringResource(R.string.ark_boarding_disabled_exit),
                    color = WarningYellow,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            // A manual board runs two txs: the deposit and the board sweep. The ASP
            // waits on the board tx, so show its own confirmation depth instead of
            // leaving an in-flight board invisible once its deposit is spent.
            if (arkState.pendingBoards.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ark_boarding_in_progress),
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                arkState.pendingBoards.forEach { board ->
                    val confsText =
                        board.confirmations?.let { confs ->
                            pluralStringResource(
                                R.plurals.ark_boarding_confs_format,
                                board.requiredConfirmations,
                                confs.coerceAtMost(board.requiredConfirmations),
                                board.requiredConfirmations,
                            )
                        } ?: stringResource(R.string.ark_boarding_confs_unavailable)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(IbisSpacing.RowStandard),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text =
                                        if (privacyMode) {
                                            "****"
                                        } else {
                                            formatArkAmount(board.amountSats, useSats)
                                        },
                                    color = TextPrimary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (board.txid.length == 64) {
                                    Text(
                                        text = "${board.txid.take(8)}…${board.txid.takeLast(8)}",
                                        color = TextTertiary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Text(
                                text = confsText,
                                color = if (board.hasRequiredConfirmations) SuccessGreen else WarningYellow,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                arkState.activeEsploraUrl
                    ?.removePrefix("https://")
                    ?.removePrefix("http://")
                    ?.trimEnd('/')
                    ?.takeIf { it.isNotBlank() }
                    ?.let { host ->
                        Text(
                            text = stringResource(R.string.ark_boarding_checked_via_format, host),
                            color = TextTertiary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
            }

            if (displayUtxos.isEmpty() && arkState.pendingBoards.isEmpty()) {
                Text(
                    text = stringResource(R.string.ark_boarding_empty),
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (displayUtxos.isNotEmpty()) {
                displayUtxos.forEach { utxo ->
                    val key = "${utxo.txid}:${utxo.vout}"
                    ArkUtxoSelectRow(
                        amountLabel =
                            if (privacyMode) {
                                "****"
                            } else {
                                formatArkAmount(utxo.amountSats, useSats)
                            },
                        statusLabel =
                            if (!utxo.isConfirmed || utxo.confirmations <= 0) {
                                stringResource(R.string.loc_1b684325)
                            } else {
                                stringResource(R.string.loc_4ab75d7f)
                            },
                        statusColor =
                            if (!utxo.isConfirmed || utxo.confirmations <= 0) {
                                WarningYellow
                            } else {
                                SuccessGreen
                            },
                        selected = key in selectedBoard,
                        enabled = utxo.isConfirmed && !exitBlocksBoard && !isBoarding,
                        onToggle = {
                            selectedBoard =
                                if (key in selectedBoard) {
                                    selectedBoard - key
                                } else {
                                    selectedBoard + key
                                }
                        },
                    )
                }
            }

            // ASP minimum board, refreshed from live Bark arkInfo() on every
            // wallet refresh; board actions re-query it live before enforcing.
            // Warns in yellow while confirmed funds sit below the limit.
            minBoard?.let { min ->
                Text(
                    text =
                        if (privacyMode) {
                            stringResource(R.string.ark_boarding_min_format, "****")
                        } else {
                            stringResource(
                                R.string.ark_boarding_min_format,
                                formatArkAmount(min, useSats),
                            )
                        },
                    color = if (confirmedTotal < min) WarningYellow else TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (belowMinBlock) {
                if (minBoard != null && confirmedTotal < minBoard) {
                    Text(
                        text = stringResource(R.string.ark_boarding_below_min_actions_note),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    Text(
                        text = stringResource(R.string.ark_boarding_recover_note),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            // Boarding is impossible below the ASP minimum (Bark rejects it), so
            // don't show permanently greyed Board buttons next to a selected
            // deposit - Recover all to L1 is the only action that can succeed.
            val boardingPossible = minBoard != null && confirmedTotal >= minBoard
            if (displayUtxos.isNotEmpty() && boardingPossible) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onBoardAmount(selectedTotal) },
                        enabled = canBoardSelected,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ArkRust),
                    ) {
                        if (isBoarding) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = ArkRust,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.ark_boarding_board_selected),
                                maxLines = 1,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onBoardAll,
                        enabled = canBoardAll,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    ) {
                        Text(
                            text = stringResource(R.string.ark_boarding_board_all),
                            maxLines = 1,
                        )
                    }
                }
            }

            // Recovery is always offered for confirmed deposits - including when
            // boarding is possible, so the full menu has both action pairs.
            if (displayUtxos.isNotEmpty() && confirmedTotal > 0L) {
                val recoverEnabled = !isRecoveringOnchain && !exitBlocksBoard
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onRequestRecover(selectedBoard.toList()) },
                        enabled = recoverEnabled && selectedTotal > 0L,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BitcoinOrange),
                    ) {
                        if (isRecoveringOnchain) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = BitcoinOrange,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                stringResource(R.string.ark_boarding_recover_selected_action),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { onRequestRecover(null) },
                        enabled = recoverEnabled,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BitcoinOrange),
                    ) {
                        if (isRecoveringOnchain) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = BitcoinOrange,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Text(
                                stringResource(R.string.ark_boarding_recover_to_l1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.ark_boarding_auto_title),
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = stringResource(R.string.ark_boarding_auto_note),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                SquareToggle(
                    checked = autoBoardEnabled,
                    onCheckedChange = onAutoBoardEnabledChange,
                    checkedColor = ArkRust,
                )
            }
        }
    }
}

@Composable
private fun ArkUtxoSelectRow(
    amountLabel: String,
    statusLabel: String,
    statusColor: Color,
    selected: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) ArkRust.copy(alpha = 0.15f) else DarkSurface)
                .clickable(enabled = enabled, onClick = onToggle)
                .padding(IbisSpacing.RowStandard),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected) ArkRust else DarkCard)
                    .border(
                        width = 1.dp,
                        color = if (selected) ArkRust else BorderColor,
                        shape = RoundedCornerShape(4.dp),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = DarkBackground,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = amountLabel,
                color = if (selected) ArkRust else TextPrimary,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = statusLabel,
                color = statusColor,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ArkVtxoSelectRow(
    amountLabel: String,
    expiryLabel: String,
    selected: Boolean,
    state: String,
    pendingRefresh: Boolean = false,
    pendingRefreshLabel: String? = null,
    /** Overrides the generic locked copy (e.g. "Pending boarding" for board VTXOs). */
    lockedLabel: String? = null,
    onToggle: () -> Unit,
) {
    val isSpendable = ArkBarkMappers.isSpendableLabel(state) && !pendingRefresh
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (selected) ArkRust.copy(alpha = 0.15f) else DarkSurface,
                )
                .clickable(enabled = isSpendable, onClick = onToggle)
                .padding(IbisSpacing.RowStandard),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (selected) ArkRust else DarkCard)
                    .border(
                        width = 1.dp,
                        color = if (selected) ArkRust else BorderColor,
                        shape = RoundedCornerShape(4.dp),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            // In-round outputs are not selectable - show a lock, never a check mark.
            when {
                selected ->
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = DarkBackground,
                        modifier = Modifier.size(14.dp),
                    )
                pendingRefresh ->
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(12.dp),
                    )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = amountLabel,
                color =
                    when {
                        pendingRefresh -> SuccessGreen
                        selected -> ArkRust
                        else -> TextPrimary
                    },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (expiryLabel.isNotBlank()) {
                Text(
                    text = expiryLabel,
                    color = TextTertiary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pendingRefresh && !pendingRefreshLabel.isNullOrBlank()) {
                Text(
                    text = pendingRefreshLabel,
                    color = SuccessGreen,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (!isSpendable && !pendingRefresh) {
                Text(
                    text = lockedLabel ?: stringResource(R.string.ark_vtxo_state_locked),
                    color = ArkRust,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun arkExitNeedsPush(state: String): Boolean =
    ArkBarkMappers.needsPushLabel(state)

/** Middle-ellipsis a 64-char txid/VTXO id so several fit on one row. */
private fun shortenArkHexId(id: String): String =
    if (id.length <= 20) id else "${id.take(8)}…${id.takeLast(8)}"
