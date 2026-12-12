package github.aeonbtc.ibiswallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import github.aeonbtc.ibiswallet.R
import github.aeonbtc.ibiswallet.ui.theme.DarkCard
import github.aeonbtc.ibiswallet.util.generateQrBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Displays a seed phrase as a plain QR code. Only used for freshly generated
 * seeds the user is already backing up; the window keeps FLAG_SECURE in place.
 */
@Composable
fun SeedQrDialog(
    seed: String,
    onDismiss: () -> Unit,
) {
    TextQrDialog(
        title = stringResource(R.string.loc_0c25a130),
        content = seed,
        contentDescription = stringResource(R.string.seed_qr_content_description),
        onDismiss = onDismiss,
    )
}

/** Generic QR display for any text payload (seed phrase, descriptor, config). */
@Composable
fun TextQrDialog(
    title: String,
    content: String,
    contentDescription: String,
    onDismiss: () -> Unit,
) {
    var bitmap by remember(content) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(content) {
        bitmap = withContext(Dispatchers.Default) { generateQrBitmap(content, cropToContent = true) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = DarkCard),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(12.dp))
                bitmap?.let { image ->
                    EnlargeableQrImage(
                        bitmap = image,
                        contentDescription = contentDescription,
                        modifier =
                            Modifier
                                .size(280.dp)
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                IbisButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Text(stringResource(R.string.loc_b01f4f95))
                }
            }
        }
    }
}
