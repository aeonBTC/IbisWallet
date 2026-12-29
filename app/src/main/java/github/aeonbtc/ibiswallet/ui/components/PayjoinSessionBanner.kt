package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinReceiverSessionSummary
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinSenderSessionSummary
import github.aeonbtc.ibiswallet.data.payjoin.PayjoinSessionStatus
import github.aeonbtc.ibiswallet.ui.components.send.SendPrimaryButton
import github.aeonbtc.ibiswallet.ui.components.send.SendReceiptLine
import github.aeonbtc.ibiswallet.ui.components.send.SendSuccessSection
import github.aeonbtc.ibiswallet.ui.components.send.abbreviateReviewAddress
import github.aeonbtc.ibiswallet.ui.components.send.reviewUsdSubtext
import github.aeonbtc.ibiswallet.ui.screens.formatAmount
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.DarkSurface
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.SuccessGreen
import github.aeonbtc.ibiswallet.ui.theme.TextPrimary
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import kotlinx.coroutines.delay

@Composable
fun PayjoinSenderSessionCard(
    session: PayjoinSenderSessionSummary,
    onApproveProposal: () -> Unit,
    onBroadcastFallback: () -> Unit,
    onCancelSession: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    useSats: Boolean = false,
    privacyMode: Boolean = false,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.sessionId, session.status) {
        while (!session.status.isTerminal && session.expiresAtMs != null) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val statusColor =
        when (session.status) {
            PayjoinSessionStatus.COMPLETED_PAYJOIN,
            PayjoinSessionStatus.COMPLETED_FALLBACK,
            -> SuccessGreen
            PayjoinSessionStatus.EXPIRED,
            PayjoinSessionStatus.FAILED,
            PayjoinSessionStatus.CANCELLED,
            -> ErrorRed
            else -> BitcoinOrange
        }
    val statusText = payjoinStatusText(session.status)
    val remainingText =
        session.expiresAtMs
            ?.takeIf { !session.status.isTerminal }
            ?.let { formatRemainingCountdown(it - nowMs) }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(IbisSpacing.Xl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (session.status == PayjoinSessionStatus.POSTING_ORIGINAL ||
                        session.status == PayjoinSessionStatus.WAITING_FOR_PROPOSAL ||
                        session.status == PayjoinSessionStatus.SIGNING_PROPOSAL
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = statusColor,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(IbisSpacing.Md))
                    }
                    StatusBadge(
                        label = stringResource(R.string.payjoin_label),
                        color = statusColor,
                    )
                }
                if (remainingText != null) {
                    Text(
                        text = remainingText,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(IbisSpacing.Md))

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            session.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }

            if (session.status == PayjoinSessionStatus.WAITING_FOR_PROPOSAL ||
                session.status == PayjoinSessionStatus.POSTING_ORIGINAL
            ) {
                Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                Text(
                    text = stringResource(R.string.payjoin_keep_open_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }

            if (session.status == PayjoinSessionStatus.PROPOSAL_READY_FOR_AUTH) {
                // The proposal changes the outputs and the fee. Approving it blind was the
                // whole risk, so show exactly what is about to be signed (F9).
                Spacer(modifier = Modifier.height(IbisSpacing.Lg))
                PayjoinReviewRow(
                    label = stringResource(R.string.loc_eaf579ea),
                    value =
                        session.recipientAddress
                            .takeIf { it.isNotBlank() }
                            ?.let { abbreviateReviewAddress(it) }
                            .orEmpty(),
                    privacyMode = privacyMode,
                    monospace = true,
                )
                PayjoinReviewRow(
                    label = stringResource(R.string.loc_890d7574),
                    value = payjoinAmountText(session.amountSats, useSats, privacyMode),
                    privacyMode = privacyMode,
                    valueSubtext =
                        reviewUsdSubtext(session.amountSats.toLong(), btcPrice, fiatCurrency, privacyMode),
                )
                val proposedFeeSats = session.proposedFeeSats
                if (proposedFeeSats != null) {
                    PayjoinReviewRow(
                        label = stringResource(R.string.loc_f72cc482),
                        value = payjoinAmountText(proposedFeeSats.toULong(), useSats, privacyMode),
                        privacyMode = privacyMode,
                        valueSubtext =
                            reviewUsdSubtext(proposedFeeSats, btcPrice, fiatCurrency, privacyMode),
                    )
                }
                val totalFeeSats = proposedFeeSats ?: session.originalFeeSats
                val feeDeltaSats = totalFeeSats - session.originalFeeSats
                if (feeDeltaSats != 0L) {
                    PayjoinReviewRow(
                        label = stringResource(R.string.payjoin_review_fee_change),
                        value =
                            payjoinAmountText(
                                (if (feeDeltaSats >= 0L) feeDeltaSats else -feeDeltaSats).toULong(),
                                useSats,
                                privacyMode,
                                prefix = if (feeDeltaSats > 0L) "+" else "-",
                            ),
                        privacyMode = privacyMode,
                    )
                }
            }

            Spacer(modifier = Modifier.height(IbisSpacing.Lg))

            when {
                session.status == PayjoinSessionStatus.PROPOSAL_READY_FOR_AUTH -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
                    ) {
                        IbisPrimaryButton(
                            onClick = onApproveProposal,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                            accentColor = BitcoinOrange,
                        ) {
                            Text(
                                text = stringResource(R.string.payjoin_action_approve_proposal),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (session.fallbackAvailable) {
                            IbisButton(
                                onClick = onBroadcastFallback,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.payjoin_action_send_fallback),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                session.status == PayjoinSessionStatus.COMPLETED_PAYJOIN ||
                    session.status == PayjoinSessionStatus.COMPLETED_FALLBACK ||
                    session.status == PayjoinSessionStatus.CANCELLED -> {
                    IbisButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    ) {
                        Text(text = stringResource(R.string.payjoin_action_dismiss))
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
                    ) {
                        if (session.fallbackAvailable) {
                            IbisPrimaryButton(
                                onClick = onBroadcastFallback,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                accentColor = BitcoinOrange,
                            ) {
                                Text(
                                    text = stringResource(R.string.payjoin_action_send_fallback),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IbisButton(
                            onClick = onCancelSession,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.payjoin_action_cancel_session),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PayjoinReceiverSessionCard(
    session: PayjoinReceiverSessionSummary,
    onBroadcastFallback: () -> Unit,
    onCancelSession: () -> Unit,
    onNewSession: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    showNewSessionButton: Boolean = true,
    onConfirmSpend: () -> Unit = {},
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(session.sessionId, session.status) {
        while (!session.status.isTerminal) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val statusColor =
        when (session.status) {
            PayjoinSessionStatus.COMPLETED_PAYJOIN,
            PayjoinSessionStatus.COMPLETED_FALLBACK,
            -> SuccessGreen
            PayjoinSessionStatus.EXPIRED,
            PayjoinSessionStatus.FAILED,
            PayjoinSessionStatus.CANCELLED,
            -> ErrorRed
            else -> BitcoinOrange
        }
    val statusText = payjoinStatusText(session.status)
    val remainingText =
        if (!session.status.isTerminal) {
            formatRemainingCountdown(session.expiresAtMs - nowMs)
        } else {
            null
        }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = DarkCard),
        border = BorderStroke(1.dp, BorderColor),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(IbisSpacing.Lg),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (session.status == PayjoinSessionStatus.WAITING_FOR_ORIGINAL ||
                        session.status == PayjoinSessionStatus.PROCESSING_ORIGINAL ||
                        session.status == PayjoinSessionStatus.PROPOSAL_SENT
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = statusColor,
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(IbisSpacing.Md))
                    }
                    StatusBadge(
                        label = stringResource(R.string.payjoin_label),
                        color = statusColor,
                    )
                }
                if (remainingText != null) {
                    Text(
                        text = remainingText,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(IbisSpacing.Sm))

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            session.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }

            Spacer(modifier = Modifier.height(IbisSpacing.Md))

            when {
                session.requiresSpendAuth && !session.status.isTerminal -> {
                    // Signing was paused because spend auth expired (lock/restart). The
                    // receive resumes only after an explicit confirmation (F10).
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
                    ) {
                        IbisPrimaryButton(
                            onClick = onConfirmSpend,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                            accentColor = BitcoinOrange,
                        ) {
                            Text(
                                text = stringResource(R.string.payjoin_action_confirm_spend),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IbisButton(
                            onClick = onCancelSession,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.payjoin_action_cancel_session),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                session.status == PayjoinSessionStatus.EXPIRED ||
                    session.status == PayjoinSessionStatus.FAILED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
                    ) {
                        if (session.fallbackAvailable) {
                            IbisPrimaryButton(
                                onClick = onBroadcastFallback,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                accentColor = BitcoinOrange,
                            ) {
                                Text(
                                    text = stringResource(R.string.payjoin_action_send_fallback),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else if (showNewSessionButton) {
                            IbisPrimaryButton(
                                onClick = onNewSession,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                accentColor = BitcoinOrange,
                            ) {
                                Text(
                                    text = stringResource(R.string.receive_payjoin_new_session),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IbisButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.payjoin_action_dismiss),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                session.status == PayjoinSessionStatus.COMPLETED_PAYJOIN ||
                    session.status == PayjoinSessionStatus.COMPLETED_FALLBACK ||
                    session.status == PayjoinSessionStatus.CANCELLED -> {
                    IbisButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
                    ) {
                        Text(text = stringResource(R.string.payjoin_action_dismiss))
                    }
                }

                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(IbisSpacing.Md),
                    ) {
                        if (session.fallbackAvailable) {
                            IbisPrimaryButton(
                                onClick = onBroadcastFallback,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                                accentColor = BitcoinOrange,
                            ) {
                                Text(
                                    text = stringResource(R.string.payjoin_action_send_fallback),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IbisButton(
                            onClick = onCancelSession,
                            modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.payjoin_action_cancel_session),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PayjoinReviewRow(
    label: String,
    value: String,
    privacyMode: Boolean,
    monospace: Boolean = false,
    valueSubtext: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(IbisSpacing.Md))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                color = if (privacyMode) TextSecondary else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!valueSubtext.isNullOrBlank()) {
                Text(
                    text = valueSubtext,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary.copy(alpha = 0.7f),
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun payjoinAmountText(
    amountSats: ULong,
    useSats: Boolean,
    privacyMode: Boolean,
    prefix: String = "",
): String {
    if (privacyMode) return HIDDEN_AMOUNT
    return prefix + formatAmount(amountSats, useSats, includeUnit = true)
}

@Composable
private fun payjoinStatusText(status: PayjoinSessionStatus): String =
    when (status) {
        PayjoinSessionStatus.INITIALIZING,
        PayjoinSessionStatus.POSTING_ORIGINAL,
        -> stringResource(R.string.payjoin_status_posting)
        PayjoinSessionStatus.WAITING_FOR_PROPOSAL -> stringResource(R.string.payjoin_status_waiting_proposal)
        PayjoinSessionStatus.PROPOSAL_READY_FOR_AUTH -> stringResource(R.string.payjoin_status_proposal_ready)
        PayjoinSessionStatus.SIGNING_PROPOSAL -> stringResource(R.string.payjoin_status_signing_proposal)
        PayjoinSessionStatus.WAITING_FOR_ORIGINAL -> stringResource(R.string.payjoin_status_waiting_payer)
        PayjoinSessionStatus.PROCESSING_ORIGINAL -> stringResource(R.string.payjoin_status_processing_original)
        PayjoinSessionStatus.PROPOSAL_SENT -> stringResource(R.string.payjoin_status_proposal_sent)
        PayjoinSessionStatus.COMPLETED_PAYJOIN -> stringResource(R.string.payjoin_status_completed)
        PayjoinSessionStatus.COMPLETED_FALLBACK -> stringResource(R.string.payjoin_status_fallback_completed)
        PayjoinSessionStatus.EXPIRED -> stringResource(R.string.payjoin_status_expired)
        PayjoinSessionStatus.FAILED -> stringResource(R.string.payjoin_status_failed)
        PayjoinSessionStatus.CANCELLED -> stringResource(R.string.payjoin_action_cancel_session)
    }

private fun formatRemainingCountdown(remainingMs: Long): String {
    val totalSecs = (remainingMs.coerceAtLeast(0L) / 1_000L)
    val mins = totalSecs / 60L
    val secs = totalSecs % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
fun PayjoinSendSuccessDialog(
    txid: String,
    recipientAddress: String,
    amountSats: ULong,
    senderFeeSats: Long,
    totalTxFeeSats: Long?,
    usedFallback: Boolean,
    useSats: Boolean,
    privacyMode: Boolean,
    btcPrice: Double? = null,
    fiatCurrency: String = SecureStorage.DEFAULT_PRICE_CURRENCY,
    onDismiss: () -> Unit,
) {
    val safeSenderFee = senderFeeSats.coerceAtLeast(0L)
    val amountText =
        if (privacyMode) {
            HIDDEN_AMOUNT
        } else {
            formatAmount(amountSats, useSats, includeUnit = true)
        }
    val typeValue =
        if (usedFallback) {
            stringResource(R.string.payjoin_receipt_fallback)
        } else {
            stringResource(R.string.payjoin_receipt_collaborative)
        }
    val typeColor = if (usedFallback) BitcoinOrange else SuccessGreen
    val recipientDisplay = recipientAddress.takeIf { it.isNotBlank() }?.let(::abbreviateReviewAddress)
    val txidDisplay = txid.takeIf { it.isNotBlank() }?.let { abbreviateReviewAddress(it, 8, 8) }

    val receiptLines =
        buildList {
            add(
                SendReceiptLine(
                    label = stringResource(R.string.tools_result_type),
                    value = typeValue,
                    valueColor = typeColor,
                ),
            )
            txidDisplay?.let { shortTxid ->
                add(
                    SendReceiptLine(
                        label = stringResource(R.string.loc_13e398d0),
                        value = shortTxid,
                        monospaceValue = true,
                    ),
                )
            }
            if (safeSenderFee > 0L) {
                add(
                    SendReceiptLine(
                        label = stringResource(R.string.loc_f72cc482),
                        value =
                            if (privacyMode) {
                                HIDDEN_AMOUNT
                            } else {
                                formatAmount(safeSenderFee.toULong(), useSats, includeUnit = true)
                            },
                        valueColor = BitcoinOrange,
                        valueSubtext =
                            reviewUsdSubtext(safeSenderFee, btcPrice, fiatCurrency, privacyMode),
                    ),
                )
            }
            if (!usedFallback && totalTxFeeSats != null && totalTxFeeSats > safeSenderFee) {
                add(
                    SendReceiptLine(
                        label = stringResource(R.string.payjoin_receipt_total_tx_fee),
                        value =
                            if (privacyMode) {
                                HIDDEN_AMOUNT
                            } else {
                                formatAmount(totalTxFeeSats.toULong(), useSats, includeUnit = true)
                            },
                        valueSubtext =
                            reviewUsdSubtext(totalTxFeeSats, btcPrice, fiatCurrency, privacyMode),
                    ),
                )
            }
            add(
                SendReceiptLine(
                    label = stringResource(R.string.loc_03eece5a),
                    value =
                        if (privacyMode) {
                            HIDDEN_AMOUNT
                        } else {
                            formatAmount(
                                (amountSats.toLong() + safeSenderFee).coerceAtLeast(0L).toULong(),
                                useSats,
                                includeUnit = true,
                            )
                        },
                    emphasize = true,
                    valueSubtext =
                        reviewUsdSubtext(
                            amountSats.toLong() + safeSenderFee,
                            btcPrice,
                            fiatCurrency,
                            privacyMode,
                        ),
                ),
            )
        }

    ScrollableDialogSurface(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = DarkSurface,
        actions = {
            SendPrimaryButton(
                text = stringResource(R.string.loc_d2c0aec0),
                accentColor = BitcoinOrange,
                onClick = onDismiss,
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.send_success_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(IbisSpacing.Md))
            StatusBadge(
                label = stringResource(R.string.payjoin_label),
                color = BitcoinOrange,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        SendSuccessSection(
            amountText = amountText,
            accentColor = BitcoinOrange,
            recipient = recipientDisplay,
            lines = receiptLines,
            amountFiatText =
                reviewUsdSubtext(amountSats.toLong(), btcPrice, fiatCurrency, privacyMode),
        )
    }
}
