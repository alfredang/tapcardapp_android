package com.tertiaryinfotech.tapcard.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.tertiaryinfotech.tapcard.model.UserSettings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.util.CardLinks
import com.tertiaryinfotech.tapcard.util.QrMode
import com.tertiaryinfotech.tapcard.util.VCard

/**
 * The QR image for [card] in [mode] on a white tile (QR scanners need the
 * contrast, in dark mode too). The WhatsApp QR carries WhatsApp's own mark.
 */
@Composable
fun CardQrImage(card: DigitalCard, mode: QrMode, settings: UserSettings, size: Dp, modifier: Modifier = Modifier) {
    val payload = remember(card, mode, settings) {
        CardLinks.qrPayload(card, mode, settings.countryCode, settings.whatsappQr)
    }
    val bitmap = remember(payload, mode) {
        VCard.qrBitmap(payload, whatsapp = mode == QrMode.WHATSAPP).asImageBitmap()
    }
    Box(
        modifier
            .clip(RoundedCornerShape(Radius.md))
            .background(Color.White)
            .padding(14.dp),
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = "QR code: " + CardLinks.caption(mode, settings.whatsappQr),
            modifier = Modifier.size(size),
        )
    }
}

/**
 * Pill switcher between the QR modes this card supports. Hidden when only one
 * mode is possible, so a brand-new unpublished card shows just the QR.
 */
@Composable
fun QrModePicker(modes: List<QrMode>, selected: QrMode, onSelect: (QrMode) -> Unit, modifier: Modifier = Modifier) {
    if (modes.size < 2) return
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        modes.forEach { mode ->
            val isSelected = mode == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) BrandBlue else Color.Transparent)
                    .semantics {
                        role = Role.Tab
                        this.selected = isSelected
                    }
                    .tappable { onSelect(mode) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    mode.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Caption under the QR, with a one-line explanation of what scanning it does. */
@Composable
fun QrCaption(card: DigitalCard, mode: QrMode, settings: UserSettings) {
    Text(
        CardLinks.caption(mode, settings.whatsappQr),
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        CardLinks.detail(card, mode, settings.countryCode, settings.whatsappQr),
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 12.dp, end = 12.dp),
    )
}

/**
 * Shown in place of the QR when the card lacks what the mode needs — one field
 * and a Save button right here, instead of a trip to the card editor.
 */
@Composable
fun QrMissingDetail(card: DigitalCard, mode: QrMode, countryCode: String, onSave: (DigitalCard) -> Unit) {
    val linkedin = mode == QrMode.LINKEDIN
    var entry by remember(card.id, mode) { mutableStateOf("") }
    val updated: DigitalCard? = when {
        linkedin -> CardLinks.linkedInUrl(card.copy(linkedin = entry.trim()))?.let { card.copy(linkedin = it) }
        entry.count(Char::isDigit) >= 6 -> card.copy(whatsapp = entry.trim())
        else -> null
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            if (linkedin) Icons.Filled.PersonAdd else Icons.Filled.AddIcCall,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(36.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (linkedin) "Add your LinkedIn profile" else "Add your WhatsApp number",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (linkedin) "Paste your profile link or handle — e.g. linkedin.com/in/yourname."
            else "Local numbers get +$countryCode added automatically.",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = entry,
            onValueChange = { entry = it },
            singleLine = true,
            placeholder = { Text(if (linkedin) "linkedin.com/in/yourname" else "9123 4567") },
            keyboardOptions = KeyboardOptions(
                keyboardType = if (linkedin) KeyboardType.Uri else KeyboardType.Phone,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        PrimaryButton("Save and show QR", enabled = updated != null) { updated?.let(onSave) }
    }
}
