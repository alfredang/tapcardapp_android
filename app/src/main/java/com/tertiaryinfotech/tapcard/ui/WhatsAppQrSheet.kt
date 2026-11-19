package com.tertiaryinfotech.tapcard.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.ocr.CardScanner
import com.tertiaryinfotech.tapcard.util.CardLinks
import com.tertiaryinfotech.tapcard.util.VCard
import kotlinx.coroutines.launch

/**
 * Settings → WhatsApp QR. Your WhatsApp contact link can't be made by another
 * app — WhatsApp issues it — so it is brought over from WhatsApp: read off a
 * screenshot of its QR code screen, or pasted. Once saved, the WhatsApp QR on
 * your card is the same code WhatsApp shows, so scanning it adds you as a
 * contact. Synced with the account (web /settings and the iOS app).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsAppQrSheet(saved: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var entry by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    val link = CardLinks.whatsappContactLink(entry)

    val screenshotPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val payloads = runCatching { CardScanner.qrPayloads(context, uri) }.getOrNull()
            val found = payloads?.firstNotNullOfOrNull(CardLinks::whatsappContactLink)
            when {
                payloads == null -> message = "Couldn't open that image."
                found != null -> {
                    entry = found
                    message = null
                }
                payloads.isEmpty() -> message = "No QR code found in that image."
                else -> message = "That QR code isn't a WhatsApp contact code."
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.page)
                .padding(bottom = 24.dp),
        ) {
            Text("WhatsApp QR", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))

            if (saved.isNotBlank()) {
                val bitmap = remember(saved) { VCard.qrBitmap(saved, whatsapp = true).asImageBitmap() }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White)
                            .padding(12.dp),
                    ) {
                        Image(bitmap = bitmap, contentDescription = "Your WhatsApp QR code", modifier = Modifier.size(170.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Scanning this adds you as a WhatsApp contact, the same as the code in WhatsApp.",
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
            }

            SectionLabel(if (saved.isBlank()) "Add your WhatsApp QR" else "Replace it")
            Spacer(Modifier.height(8.dp))
            OutlinedActionButton("Read from a screenshot", Icons.Filled.PhotoLibrary) {
                screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            Spacer(Modifier.height(10.dp))
            OutlinedActionButton("Paste link", Icons.Filled.ContentPaste) {
                entry = clipboard.getText()?.text.orEmpty()
                message = if (CardLinks.whatsappContactLink(entry) == null) "The clipboard has no WhatsApp QR link." else null
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = entry,
                onValueChange = {
                    entry = it
                    message = null
                },
                placeholder = { Text("https://wa.me/qr/…") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            val problem = message ?: if (entry.isNotBlank() && link == null) {
                "That isn't a WhatsApp QR link — it looks like wa.me/qr/…"
            } else null
            if (problem != null) {
                Spacer(Modifier.height(6.dp))
                Text(problem, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "In WhatsApp, open Settings and tap the QR icon next to your name. Take a screenshot of the code, " +
                    "or tap share and copy the link, then come back here.",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(18.dp))
            PrimaryButton("Save", enabled = link != null && link != saved) {
                link?.let(onSave)
                entry = ""
            }
            if (saved.isNotBlank()) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Remove — open a chat instead", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Without it, your WhatsApp QR opens a chat with you and an intro message ready to send.",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
