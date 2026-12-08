package com.tertiaryinfotech.tapcard.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.Lead
import com.tertiaryinfotech.tapcard.model.ContactTags
import com.tertiaryinfotech.tapcard.model.hasTag
import com.tertiaryinfotech.tapcard.model.tagList
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlueDeep
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.util.launchSafely
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(vm: CardViewModel) {
    var query by remember { mutableStateOf("") }
    var filterTag by remember { mutableStateOf<String?>(null) }
    var showTagManager by remember { mutableStateOf(false) }
    val shareMyCard = { vm.cards.firstOrNull()?.let { vm.openShare(it) } ?: Unit }
    // A screenshot of an email signature or a web page → a contact.
    val pickScreenshot = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importScreenshot(uri)
    }
    // A photo of a signature on a computer screen or paper, read the same way.
    val photographSignature = rememberSignaturePhoto(vm)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (!vm.isAuthenticated) {
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp, vertical = 20.dp)) {
                TabHeader(vm, "Contacts")
                SignedOutState(
                    icon = Icons.Filled.Groups,
                    title = "Keep your connections",
                    message = "Sign in to capture leads from your card and save the people you meet.",
                    onSignIn = vm::openAuth,
                )
            }
            return@Scaffold
        }

        // A category deleted or renamed elsewhere drops out of the filter.
        val activeFilter = filterTag?.takeIf { tag -> vm.contactTags.any { ContactTags.same(it, tag) } }

        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                TabHeader(vm, "Contacts", "Leads and people you've saved") {
                    IconButton(onClick = shareMyCard) {
                        Icon(Icons.Filled.Share, contentDescription = "Share my card", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = vm::startScan) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = "Scan a business card", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(onClick = { vm.openContactForm() }) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Add contact", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CaptureButton("Scan a card", Icons.Filled.DocumentScanner, Modifier.fillMaxWidth(), onClick = vm::startScan)
                    SignatureCaptureRow(
                        onPhoto = photographSignature,
                        onScreenshot = {
                            pickScreenshot.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                }
            }

            item { SearchField(query, onChange = { query = it }) }

            item {
                CategoryBar(
                    tags = vm.contactTags,
                    contacts = vm.contacts,
                    selected = activeFilter,
                    onSelect = { filterTag = it },
                    onManage = { showTagManager = true },
                )
            }

            val q = query.trim()
            val leads = when {
                activeFilter != null -> emptyList() // leads have no categories
                q.isBlank() -> vm.leads
                else -> vm.leads.filter { leadMatches(it, q) }
            }
            val contacts = vm.contacts
                .filter { activeFilter == null || it.hasTag(activeFilter) }
                .filter { q.isBlank() || contactMatches(it, q) }

            if (vm.isPeopleLoading && vm.leads.isEmpty() && vm.contacts.isEmpty()) {
                item { LoadingRow() }
            }

            if (leads.isNotEmpty()) {
                item { SectionHeader("NEW LEADS", leads.size) }
                items(leads, key = { it.id }) { lead ->
                    LeadRow(lead, onSave = { vm.saveLeadAsContact(lead) }, onDismiss = { vm.dismissLead(lead) })
                }
            }

            if (contacts.isNotEmpty()) {
                item { SectionHeader("SAVED CONTACTS", contacts.size) }
                items(contacts, key = { it.id }) { contact ->
                    ContactRow(
                        contact,
                        links = ContactLinks(contact, vm.settings.countryCode),
                        photo = vm.cardPhotoFile(contact.id),
                        photoVersion = vm.cardPhotoVersion,
                        onClick = { vm.openContactForm(contact) },
                    )
                }
            }

            // Empty states: no search matches, an empty category, or genuinely no contacts.
            if (!vm.isPeopleLoading && leads.isEmpty() && contacts.isEmpty()) {
                when {
                    q.isNotBlank() -> item { NoSearchResults(q) }
                    activeFilter != null -> item { EmptyCategory(activeFilter) }
                    else -> item { EmptyPeople(onShare = shareMyCard) }
                }
            }
        }
    }

    if (showTagManager) TagManagerSheet(vm) { showTagManager = false }
}

/** "Scan a card": capture someone from their paper business card. */
@Composable
private fun CaptureButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(BrandBlue.copy(alpha = 0.10f))
            .border(1.dp, BrandBlue.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .tappable(onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = BrandBlue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

/**
 * "Add from a signature or screenshot": photograph an email signature on a
 * screen or paper (first), or pick a screenshot. Both are read by the
 * signature reader, not the business-card scan.
 */
@Composable
private fun SignatureCaptureRow(onPhoto: () -> Unit, onScreenshot: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BrandBlue.copy(alpha = 0.10f))
                .border(1.dp, BrandBlue.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .tappable { menuOpen = true }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Screenshot, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Add from a signature or screenshot", color = BrandBlue, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(
                    "Photograph an email signature, or pick a screenshot",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Take a photo of a signature") },
                leadingIcon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                onClick = { menuOpen = false; onPhoto() },
            )
            DropdownMenuItem(
                text = { Text("Choose a screenshot") },
                leadingIcon = { Icon(Icons.Filled.Screenshot, contentDescription = null) },
                onClick = { menuOpen = false; onScreenshot() },
            )
        }
    }
}

private fun leadMatches(l: Lead, q: String) =
    listOf(l.displayName, l.company, l.email, l.phone).any { it.contains(q, ignoreCase = true) }

private fun contactMatches(c: Contact, q: String) =
    listOf(c.displayName, c.subtitle, c.email, c.phone).any { it.contains(q, ignoreCase = true) }

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text("Search contacts", color = MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun NoSearchResults(query: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text("No matches for “$query”", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun SectionHeader(text: String, count: Int) {
    Text(
        "$text · $count",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp),
    )
}

@Composable
private fun LoadingRow() {
    Row(
        Modifier.fillMaxWidth().padding(top = 40.dp),
        horizontalArrangement = Arrangement.Center,
    ) { CircularProgressIndicator(color = BrandBlue) }
}

@Composable
private fun LeadRow(lead: Lead, onSave: () -> Unit, onDismiss: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(18.dp), spotColor = Color.Black.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) {
        Text(lead.displayName, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        val sub = listOf(lead.company, lead.email, lead.phone).filter { it.isNotBlank() }.joinToString(" · ")
        if (sub.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (lead.message.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("“${lead.message}”", fontSize = 13.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(BrandBlue, BrandBlueDeep)))
                    .tappable(onSave)
                    .padding(vertical = 11.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
            Row(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .tappable(onDismiss)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Dismiss", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            }
        }
    }
}

// A small, pleasant palette; each contact gets a stable colour from its name so
// the list reads like a real directory rather than a wall of identical avatars.
private val AvatarColors = listOf(
    0xFF2563EB, 0xFF7C3AED, 0xFFDB2777, 0xFFEA580C,
    0xFF059669, 0xFF0891B2, 0xFFD97706, 0xFF4F46E5,
).map(::Color)

private fun avatarColor(seed: String): Color =
    AvatarColors[abs(seed.hashCode()) % AvatarColors.size]

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactRow(
    contact: Contact,
    links: ContactLinks,
    photo: java.io.File?,
    photoVersion: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val color = avatarColor(contact.displayName)
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(18.dp), spotColor = Color.Black.copy(alpha = 0.06f), ambientColor = Color.Black.copy(alpha = 0.04f))
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                // Tap to open; long-press for Call / WhatsApp / Email.
                .combinedClickable(onClick = onClick, onLongClick = { menu = true })
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.78f)))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    contact.displayName.take(1).uppercase(),
                    color = Color.White,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    contact.displayName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val secondary = contact.subtitle.ifBlank { contact.email.ifBlank { contact.phone } }
                if (secondary.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(secondary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                val tags = contact.tagList
                if (tags.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Sell, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tags.joinToString(" · "), fontSize = 12.sp, fontWeight = FontWeight.Medium, color = BrandBlue, maxLines = 1)
                    }
                }
            }
            CardPhotoThumbnail(photo, photoVersion, Modifier.padding(start = 8.dp))
            // One-tap reach-out actions, when we have the detail.
            links.callTargets.firstOrNull()?.let { (_, number) ->
                Spacer(Modifier.width(8.dp))
                QuickAction(Icons.Filled.Call, "Call ${contact.displayName}") { context.dial(number) }
            }
            links.email?.let { url ->
                Spacer(Modifier.width(8.dp))
                QuickAction(Icons.Filled.Email, "Email ${contact.displayName}") { context.openLink(url, "No email app available") }
            }
        }
        ContactActionsMenu(links, expanded = menu, onDismiss = { menu = false })
    }
}

@Composable
private fun EmptyCategory(tag: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Sell, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text("No contacts in $tag", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(
            "Open a contact and tap $tag under Categories to add it here.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun QuickAction(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(BrandBlue.copy(alpha = 0.10f))
            .tappable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = BrandBlue, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun EmptyPeople(onShare: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 56.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Groups, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("No contacts yet", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            "When you share your card and they share their details back, it will appear here.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        PrimaryButton("Share my card", icon = Icons.Filled.Share, onClick = onShare)
    }
}
