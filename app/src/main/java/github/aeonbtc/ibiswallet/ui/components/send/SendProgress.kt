package github.aeonbtc.ibiswallet.ui.components.send

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import github.aeonbtc.ibiswallet.ui.components.IbisButton
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import github.aeonbtc.ibiswallet.ui.theme.BorderColor
import github.aeonbtc.ibiswallet.ui.theme.DarkSurfaceVariant
import github.aeonbtc.ibiswallet.ui.theme.IbisMotion
import github.aeonbtc.ibiswallet.ui.theme.IbisSpacing
import github.aeonbtc.ibiswallet.ui.theme.IbisText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.res.stringResource
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary

/** Where a step in a send progress list currently sits. */
enum class SendStepState {
    Pending,
    Active,
    Complete,
}

/** One line in the send progress list. */
@Immutable
data class SendStep(
    val title: String,
    val detail: String? = null,
    val state: SendStepState = SendStepState.Pending,
)

/**
 * Progress list shared by every rail's send dialog.
 *
 * Completed steps get a filled accent circle with a check, the active step gets an
 * accent spinner, and pending steps a hollow ring, connected by a hairline rail. Only
 * states the rail can actually observe should be marked active: a step that can never
 * advance is worse than no step at all.
 */
@Composable
fun SendProgressSection(
    steps: List<SendStep>,
    accentColor: Color,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        steps.forEachIndexed { index, step ->
            SendProgressStepRow(
                step = step,
                accentColor = accentColor,
                isLast = index == steps.lastIndex,
            )
        }
    }
}

@Composable
private fun SendProgressStepRow(
    step: SendStep,
    accentColor: Color,
    isLast: Boolean,
) {
    val titleColor by animateColorAsState(
        targetValue =
            if (step.state == SendStepState.Pending) {
                TextSecondary
            } else {
                MaterialTheme.colorScheme.onBackground
            },
        animationSpec = IbisMotion.quickSpec(),
        label = "sendStepTitleColor",
    )
    val stateLabel =
        when (step.state) {
            SendStepState.Pending -> "pending"
            SendStepState.Active -> "in progress"
            SendStepState.Complete -> "done"
        }
    val announcement = listOfNotNull(step.title, stateLabel, step.detail).joinToString(". ")

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 4.dp)
                .semantics(mergeDescendants = true) {
                    contentDescription = announcement
                    if (step.state == SendStepState.Active) {
                        liveRegion = LiveRegionMode.Polite
                    }
                },
    ) {
        Column(
            modifier = Modifier.fillMaxHeight().width(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SendStepIndicator(state = step.state, accentColor = accentColor)
            if (!isLast) {
                Box(
                    modifier =
                        Modifier
                            .padding(top = 4.dp)
                            .width(1.dp)
                            .weight(1f)
                            .background(BorderColor.copy(alpha = 0.45f)),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(bottom = if (isLast) 0.dp else 8.dp),
        ) {
            Text(
                text = step.title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor,
                fontWeight = if (step.state == SendStepState.Active) FontWeight.Bold else FontWeight.Medium,
            )
            if (!step.detail.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = step.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun SendStepIndicator(
    state: SendStepState,
    accentColor: Color,
) {
    Box(
        modifier = Modifier.size(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            SendStepState.Complete ->
                Box(
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(12.dp),
                    )
                }

            SendStepState.Active ->
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = accentColor,
                    strokeWidth = 2.dp,
                )

            SendStepState.Pending ->
                Box(
                    modifier =
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .border(width = 1.dp, color = BorderColor.copy(alpha = 0.6f), shape = CircleShape),
                )
        }
    }
}

/**
 * Amount and destination kept visible while the payment is in flight.
 *
 * The single-recipient rails used to replace the whole review body with the step list,
 * which hid exactly what the user wanted to double-check.
 */
@Composable
fun SendSummary(
    amountText: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    destination: String? = null,
    amountSubtext: String? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(DarkSurfaceVariant)
                .padding(IbisSpacing.RowStandard),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = amountText,
            style = IbisText.rowTitleLarge,
            color = accentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!amountSubtext.isNullOrBlank()) {
            Text(
                text = amountSubtext,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!destination.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = destination,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Shortens a payment destination for the in-flight summary.
 *
 * Addresses and invoices are long; the summary only needs enough to recognise the
 * recipient the user just authorised.
 */
fun abbreviateProgressTarget(
    value: String,
    prefix: Int = 12,
    suffix: Int = 8,
): String {
    val trimmed = value.trim()
    return if (trimmed.length <= prefix + suffix + 3) {
        trimmed
    } else {
        trimmed.take(prefix) + "..." + trimmed.takeLast(suffix)
    }
}

/** One label/value pair in the payment receipt. */
@Immutable
data class SendReceiptLine(
    val label: String,
    val value: String,
    val valueColor: Color? = null,
    /** Draws a divider above this line and bolds the value. */
    val emphasize: Boolean = false,
    val monospaceValue: Boolean = false,
    /** Fiat equivalent rendered under the value, mirroring the review rows. */
    val valueSubtext: String? = null,
)

/** Receipt captured at send time, so the confirmation survives the form reset. */
@Immutable
data class SendSuccessInfo(
    val amountText: String,
    val recipient: String? = null,
    val lines: List<SendReceiptLine> = emptyList(),
    /** Fiat equivalent of the headline amount, shown under it when a price source is on. */
    val amountFiatText: String? = null,
)

/**
 * Shared success body for every send dialog.
 *
 * Mirrors the transaction review layout underneath the confirmation: the headline
 * amount, then recipient, fee and total. The recipient is only shown once here - the
 * headline is the amount, so the receipt never repeats it.
 */
@Composable
fun SendSuccessSection(
    amountText: String?,
    accentColor: Color,
    modifier: Modifier = Modifier,
    recipient: String? = null,
    lines: List<SendReceiptLine> = emptyList(),
    amountFiatText: String? = null,
) {
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = appeared,
            enter =
                fadeIn(IbisMotion.standard) +
                    scaleIn(
                        initialScale = 0.7f,
                        animationSpec = IbisMotion.settle,
                    ),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        if (!amountText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = amountText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!amountFiatText.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(IbisSpacing.Xs))
                Text(
                    text = amountFiatText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!recipient.isNullOrBlank() || lines.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!recipient.isNullOrBlank()) {
                    SendReceiptRow(
                        label = stringResource(R.string.loc_eaf579ea),
                        value = recipient,
                        monospaceValue = true,
                    )
                    if (lines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                lines.forEachIndexed { index, line ->
                    if (line.emphasize) {
                        HorizontalDivider(color = BorderColor.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    SendReceiptRow(
                        label = line.label,
                        value = line.value,
                        valueColor = line.valueColor,
                        monospaceValue = line.monospaceValue,
                        emphasize = line.emphasize,
                        valueSubtext = line.valueSubtext,
                    )
                    val next = lines.getOrNull(index + 1)
                    if (next != null && !next.emphasize) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SendReceiptRow(
    label: String,
    value: String,
    valueColor: Color? = null,
    monospaceValue: Boolean = false,
    emphasize: Boolean = false,
    valueSubtext: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = value,
                style =
                    if (monospaceValue) {
                        MaterialTheme.typography.bodySmall
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                fontFamily = if (monospaceValue) FontFamily.Monospace else null,
                fontWeight = if (emphasize) FontWeight.SemiBold else FontWeight.Medium,
                color = valueColor ?: MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.End,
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
/** Primary accent action used by every send dialog. */
@Composable
fun SendPrimaryButton(
    text: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    IbisPrimaryButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        enabled = enabled && !loading,
        accentColor = accentColor,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = accentColor,
                strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/** Outlined secondary action used by every send dialog. */
@Composable
fun SendSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    IbisButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        enabled = enabled,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}