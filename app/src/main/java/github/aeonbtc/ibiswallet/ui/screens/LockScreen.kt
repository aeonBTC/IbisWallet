package github.aeonbtc.ibiswallet.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.data.local.SecureStorage
import github.aeonbtc.ibiswallet.ui.components.IbisPrimaryButton
import github.aeonbtc.ibiswallet.ui.theme.BitcoinOrange
import github.aeonbtc.ibiswallet.ui.theme.DarkBackground
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.ui.theme.ErrorRed
import github.aeonbtc.ibiswallet.ui.theme.TextSecondary
import github.aeonbtc.ibiswallet.ui.theme.animationsDisabled
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import java.security.SecureRandom

private const val MIN_PIN_LENGTH = 4
private const val MAX_PIN_LENGTH = 12

@Composable
fun LockScreen(
    securityMethod: SecureStorage.SecurityMethod,
    onPinEntered: suspend (String) -> Boolean,
    onBiometricRequest: () -> Unit,
    isBiometricAvailable: Boolean = false,
    randomizePinPad: Boolean = false,
    isDuressWithBiometric: Boolean = false,
    promptMessage: String? = null,
    onCancel: (() -> Unit)? = null,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var attempts by remember { mutableIntStateOf(0) }
    var pendingValidation by remember { mutableStateOf(false) }
    var failureTick by remember { mutableIntStateOf(0) }
    val pinMaxLength = MAX_PIN_LENGTH
    val incorrectPinMsg = stringResource(R.string.loc_0a18f141)
    val tooManyAttemptsMsg = stringResource(R.string.loc_364b0d65)

    // Shake the dots on a rejected PIN so the failure reads as a response, not just text.
    val shakeOffset = remember { Animatable(0f) }
    val context = LocalContext.current
    val shakeAmplitude = with(LocalDensity.current) { 9.dp.toPx() }
    LaunchedEffect(failureTick) {
        if (failureTick == 0 || animationsDisabled(context)) return@LaunchedEffect
        val amplitude = shakeAmplitude
        shakeOffset.animateTo(
            targetValue = 0f,
            animationSpec =
                keyframes {
                    durationMillis = 320
                    -amplitude at 45
                    amplitude at 105
                    -amplitude * 0.6f at 170
                    amplitude * 0.35f at 230
                    0f at 320
                },
        )
    }

    // Auto-trigger biometric on first composition if biometric is the security method
    // Skip auto-trigger in duress+biometric mode (the C button is the hidden trigger)
    LaunchedEffect(securityMethod) {
        if (securityMethod == SecureStorage.SecurityMethod.BIOMETRIC && isBiometricAvailable && !isDuressWithBiometric) {
            onBiometricRequest()
        }
    }

    // Handle delayed PIN validation so user can see the last dot
    LaunchedEffect(pendingValidation) {
        if (pendingValidation) {
            delay(5.milliseconds)
            val success = onPinEntered(pin)
            if (!success) {
                attempts++
                failureTick++
                error =
                    if (attempts >= SecureStorage.MAX_PIN_ATTEMPTS) {
                        tooManyAttemptsMsg
                    } else {
                        incorrectPinMsg
                    }
                pin = ""
            }
            pendingValidation = false
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onCancel != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    TextButton(onClick = onCancel) {
                        Text(
                            text = stringResource(R.string.loc_51bac044),
                            color = TextSecondary,
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            Text(
                text =
                    promptMessage
                        ?: when {
                            isDuressWithBiometric -> stringResource(R.string.loc_bf4a5bdb)
                            securityMethod == SecureStorage.SecurityMethod.BIOMETRIC ->
                                stringResource(R.string.loc_cabf9832)
                            securityMethod == SecureStorage.SecurityMethod.PIN ->
                                stringResource(R.string.loc_bf4a5bdb)
                            else -> ""
                        },
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
            )

            // PIN dots indicator - fixed height container to prevent layout jumps
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .graphicsLayer { translationX = shakeOffset.value },
                contentAlignment = Alignment.Center,
            ) {
                if (pin.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(pin.length) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(BitcoinOrange),
                            )
                        }
                    }
                }
            }

            // Error message - fixed height to prevent layout jumps
            Box(
                modifier = Modifier.heightIn(min = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Biometric button (for biometric mode or as fallback option)
            // Hidden in duress+biometric mode - the C button is the secret trigger
            if (securityMethod == SecureStorage.SecurityMethod.BIOMETRIC && isBiometricAvailable && !isDuressWithBiometric) {
                IconButton(
                    onClick = { onBiometricRequest() },
                    modifier =
                        Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(DarkCard),
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = stringResource(R.string.loc_d00009b0),
                        tint = BitcoinOrange,
                        modifier = Modifier.size(48.dp),
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.loc_10459bad),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Number pad
            NumberPad(
                backspaceContentDescription = stringResource(R.string.loc_3d1100cc),
                biometricContentDescription = stringResource(R.string.loc_d00009b0),
                onNumberClick = { number ->
                    if (pin.length < pinMaxLength && !pendingValidation) {
                        val newPin = pin + number
                        pin = newPin
                        error = null

                    }
                },
                onBackspaceClick = {
                    if (pin.isNotEmpty()) {
                        pin = pin.dropLast(1)
                        error = null
                    }
                },
                onConfirmClick =
                    if (pin.length >= MIN_PIN_LENGTH && !pendingValidation) {
                        { pendingValidation = true }
                    } else {
                        null
                    },
                onBiometricClick =
                    if (isBiometricAvailable && securityMethod == SecureStorage.SecurityMethod.BIOMETRIC && !isDuressWithBiometric) {
                        { onBiometricRequest() }
                    } else {
                        null
                    },
                // In duress+biometric mode, the "C" button clears input and triggers biometric
                onClearWithBiometricClick =
                    if (isDuressWithBiometric && isBiometricAvailable) {
                        {
                            pin = ""
                            error = null
                            onBiometricRequest()
                        }
                    } else {
                        null
                    },
                randomizeNumbers = randomizePinPad,
            )
        }
    }
}

@Composable
private fun NumberPad(
    backspaceContentDescription: String,
    biometricContentDescription: String,
    onNumberClick: (String) -> Unit,
    onBackspaceClick: () -> Unit,
    onConfirmClick: (() -> Unit)? = null,
    onBiometricClick: (() -> Unit)? = null,
    onClearWithBiometricClick: (() -> Unit)? = null,
    randomizeNumbers: Boolean = false,
) {
    val numbers = remember(randomizeNumbers) { buildNumberPadRows(randomizeNumbers) }

    val keypadButtonSize = 72.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        numbers.forEachIndexed { rowIndex, row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEachIndexed { colIndex, number ->
                    when {
                        // Bottom-left - "C" (clear+biometric) button, biometric button, or empty
                        rowIndex == 3 && colIndex == 0 -> {
                            if (onClearWithBiometricClick != null) {
                                // Disguised "C" button - looks like a clear button,
                                // actually clears input and triggers biometric prompt
                                Button(
                                    onClick = onClearWithBiometricClick,
                                    modifier = Modifier.size(keypadButtonSize),
                                    shape = CircleShape,
                                    colors =
                                        ButtonDefaults.buttonColors(
                                            containerColor = DarkCard,
                                            contentColor = TextSecondary,
                                        ),
                                    contentPadding = PaddingValues(0.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.loc_3dd7ffa7),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontSize = 28.sp,
                                    )
                                }
                            } else if (onBiometricClick != null) {
                                IconButton(
                                    onClick = onBiometricClick,
                                    modifier =
                                        Modifier
                                            .size(keypadButtonSize)
                                            .clip(CircleShape)
                                            .background(DarkCard),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = biometricContentDescription,
                                        tint = BitcoinOrange,
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.size(keypadButtonSize))
                            }
                        }
                        // Bottom-right - confirm button (when available) stacked with backspace
                        rowIndex == 3 && colIndex == 2 -> {
                            IconButton(
                                onClick = onBackspaceClick,
                                modifier =
                                    Modifier
                                        .size(keypadButtonSize)
                                        .clip(CircleShape)
                                        .background(DarkCard),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = backspaceContentDescription,
                                    tint = TextSecondary,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        // Number buttons
                        number.isNotEmpty() -> {
                            Button(
                                onClick = { onNumberClick(number) },
                                modifier = Modifier.size(keypadButtonSize),
                                shape = CircleShape,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = DarkCard,
                                        contentColor = MaterialTheme.colorScheme.onBackground,
                                    ),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text(
                                    text = number,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontSize = 28.sp,
                                )
                            }
                        }
                        // Empty space
                        else -> {
                            Spacer(modifier = Modifier.size(keypadButtonSize))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        IbisPrimaryButton(
            onClick = { onConfirmClick?.invoke() },
            enabled = onConfirmClick != null,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 240.dp)
                    .heightIn(min = 48.dp),
            accentColor = BitcoinOrange,
        ) {
            Text(
                text = stringResource(R.string.loc_6d48b5d9),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

private fun buildNumberPadRows(randomizeNumbers: Boolean): List<List<String>> {
    if (!randomizeNumbers) {
        return listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", ""),
        )
    }

    val digits =
        mutableListOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9").apply {
            val random = SecureRandom()
            for (index in lastIndex downTo 1) {
                val swapIndex = random.nextInt(index + 1)
                val temp = this[index]
                this[index] = this[swapIndex]
                this[swapIndex] = temp
            }
        }

    return listOf(
        listOf(digits[0], digits[1], digits[2]),
        listOf(digits[3], digits[4], digits[5]),
        listOf(digits[6], digits[7], digits[8]),
        listOf("", digits[9], ""),
    )
}
