package com.tertiaryinfotech.tapcard.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.vm.CardViewModel

/**
 * Check-and-save form for a new contact. A scanned card arrives pre-filled
 * (read on-device), "Enter manually" arrives blank, and a contact whose save
 * was interrupted by an expired session arrives exactly as it was left. Every
 * field is editable, so a misread name or number is fixed before it's saved.
 */
@Composable
fun ContactReviewScreen(vm: CardViewModel) {
    val contact = vm.contactDraft
    val scanned = !vm.contactManualEntry && !vm.contactRestored
    BackHandler { vm.discardContactDraft() }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Spacer(Modifier.height(2.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .tappable(vm::discardContactDraft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(4.dp))
                ScreenTitle(
                    if (contact.id.isBlank()) "New contact" else "Edit contact",
                    when {
                        vm.contactRestored -> "Picked up where you left off"
                        scanned -> "Check the details, then save"
                        else -> "Enter their details to save them"
                    },
                )
            }

            if (vm.contactRestored) {
                Text(
                    "Your session had expired before this contact could be saved. Nothing was lost — check it and save.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                )
            } else if (scanned && contact == Contact()) {
                Text(
                    "Nothing could be read from that scan. Fill the details in by hand, or go back and scan again.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            EditContactSection {
                EditField("Name", contact.name, Icons.Filled.Person) { vm.contactDraft = contact.copy(name = it) }
                EditField("Job title", contact.position, Icons.Filled.Badge) { vm.contactDraft = contact.copy(position = it) }
                EditField("Company", contact.company, Icons.Filled.Apartment) { vm.contactDraft = contact.copy(company = it) }
                EditField("Email", contact.email, Icons.Filled.Email, KeyboardType.Email) { vm.contactDraft = contact.copy(email = it) }
                EditField("Phone", contact.phone, Icons.Filled.Phone, KeyboardType.Phone) { vm.contactDraft = contact.copy(phone = it) }
                EditField("WhatsApp", contact.whatsapp, Icons.AutoMirrored.Filled.Chat, KeyboardType.Phone) { vm.contactDraft = contact.copy(whatsapp = it) }
                EditField("Address", contact.address, Icons.Filled.LocationOn, singleLine = false) { vm.contactDraft = contact.copy(address = it) }
                EditField("Notes", contact.notes, Icons.Filled.Description, singleLine = false) { vm.contactDraft = contact.copy(notes = it) }
                EditField("Tags (comma separated)", contact.tags, Icons.Filled.Link) { vm.contactDraft = contact.copy(tags = it) }
            }

            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Save contact",
                loading = vm.isSaving,
                enabled = contact.name.isNotBlank(),
            ) { vm.saveScannedContact(contact) }
            if (contact.name.isBlank()) {
                Text(
                    "Add a name to save this contact.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun EditContactSection(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    SectionLabel("CONTACT DETAILS")
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(Radius.md))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
private fun EditField(
    label: String,
    value: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        singleLine = singleLine,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth(),
    )
}
