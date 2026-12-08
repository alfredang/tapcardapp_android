package com.tertiaryinfotech.tapcard.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.ContactMerge
import com.tertiaryinfotech.tapcard.model.ContactTags
import com.tertiaryinfotech.tapcard.model.Opportunities
import com.tertiaryinfotech.tapcard.model.Task
import com.tertiaryinfotech.tapcard.model.hasTag
import com.tertiaryinfotech.tapcard.model.tagList
import com.tertiaryinfotech.tapcard.model.withTags
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.util.ContactBanner
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The contact form: a scanned card to check (pre-filled, read on-device), a
 * match it updates, a new contact, or a saved one to edit. Office, website,
 * LinkedIn and opportunities live in the contact's notes on the server; here
 * they are fields, written back only on save.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactReviewScreen(vm: CardViewModel) {
    val contact = vm.contactDraft
    val details = vm.contactDetails
    val merge = vm.contactMerge?.takeIf { !vm.contactKeptSeparate }
    val context = LocalContext.current
    var addingTag by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf(false) }
    BackHandler { vm.discardContactDraft() }

    // A just-scanned photo, else the saved contact's photo on this phone.
    val scanned = vm.contactPhoto
    val photo by produceState<Bitmap?>(null, scanned, contact.id, vm.cardPhotoVersion) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    scanned != null -> BitmapFactory.decodeByteArray(scanned, 0, scanned.size)
                    contact.id.isNotBlank() -> vm.cardPhotoFile(contact.id)?.takeIf { it.exists() }
                        ?.let { BitmapFactory.decodeFile(it.path) }
                    else -> null
                }
            }.getOrNull()
        }
    }

    // A screenshot has no paper card: its banner follows the fields as they change.
    val banner by produceState<Bitmap?>(null, vm.contactPhotoIsBanner, contact, details) {
        if (!vm.contactPhotoIsBanner) {
            value = null
            return@produceState
        }
        delay(if (value == null) 0 else 250)
        value = withContext(Dispatchers.Default) { runCatching { ContactBanner.render(contact, details) }.getOrNull() }
    }
    val shownPhoto = if (vm.contactPhotoIsBanner) banner else photo
    var editingTask by remember { mutableStateOf<OpportunityForm?>(null) }
    var editingAppt by remember { mutableStateOf<AppointmentForm?>(null) }
    val saved = contact.id.isNotBlank()
    LaunchedEffect(contact.id) { if (contact.id.isNotBlank()) vm.refreshPlanner() }

    val links = ContactLinks(contact, vm.settings.countryCode, office = details.office)
    val title = when {
        merge != null -> if (merge.isLead) "Update lead" else "Update contact"
        contact.id.isBlank() -> "New contact"
        else -> "Edit contact"
    }
    fun edit(change: (Contact) -> Contact) { vm.contactDraft = change(vm.contactDraft) }
    fun editDetails(change: (com.tertiaryinfotech.tapcard.model.ContactNotes) -> com.tertiaryinfotech.tapcard.model.ContactNotes) {
        vm.contactDetails = change(vm.contactDetails)
    }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .tappable(vm::discardContactDraft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.weight(1f))
                    if (contact.id.isNotBlank() && merge == null) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .tappable { confirmDelete = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete contact", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                ScreenTitle(
                    title,
                    when {
                        vm.contactRestored -> "Picked up where you left off"
                        vm.contactFromScan -> "Check the details, then save"
                        else -> null
                    },
                )
            }

            if (vm.contactRestored) {
                Notice("Your session had expired before this contact could be saved. Nothing was lost — check it and save.")
            } else if (vm.contactFromScan && merge == null && contact == Contact()) {
                Notice("Nothing could be read from that scan. Fill the details in by hand, or go back and scan again.")
            }

            // Fill in a new email, phone… from a photo or screenshot of the same
            // person, into this form (saved only with Save).
            PictureUpdateRow(vm)

            shownPhoto?.let { bitmap ->
                Image(
                    bitmap.asImageBitmap(),
                    contentDescription = "Business card — tap to enlarge",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .clip(RoundedCornerShape(Radius.md))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(Radius.md))
                        .tappable { viewingPhoto = true },
                )
            }

            if (vm.contactPhotoIsBanner) {
                Notice("Read from a signature photo or screenshot. The card above is drawn from these details and saved as the contact's card photo.")
            }
            merge?.let { MergeBanner(it, hasPhoto = scanned != null || vm.contactPhotoIsBanner, onKeepSeparate = vm::keepContactSeparate) }

            if (!links.isEmpty) ContactActionBar(links)

            FormSection("Person") {
                Field("Name", contact.name, Icons.Filled.Person) { v -> edit { it.copy(name = v) } }
                Field("Position", contact.position, Icons.Filled.Badge) { v -> edit { it.copy(position = v) } }
            }

            FormSection("Company") {
                Field("Company name", contact.company, Icons.Filled.Apartment) { v -> edit { it.copy(company = v) } }
                Field("Office no.", details.office, Icons.Filled.Call, KeyboardType.Phone) { v -> editDetails { it.copy(office = v) } }
                val site = webUrl(details.website)
                Field(
                    "Website",
                    details.website,
                    Icons.Filled.Language,
                    KeyboardType.Uri,
                    trailing = site?.let {
                        {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .tappable { context.openLink(it, "No browser available") },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open website", tint = BrandBlue)
                            }
                        }
                    },
                ) { v -> editDetails { it.copy(website = v) } }
            }

            FormSection("Reach them") {
                Field("Email", contact.email, Icons.Filled.Email, KeyboardType.Email) { v -> edit { it.copy(email = v) } }
                Field("Mobile", contact.phone, Icons.Filled.Phone, KeyboardType.Phone) { v -> edit { it.copy(phone = v) } }
                Field(
                    "WhatsApp",
                    contact.whatsapp,
                    Icons.AutoMirrored.Filled.Chat,
                    KeyboardType.Phone,
                    // No way to look a number up on WhatsApp; most mobiles are on it.
                    trailing = if (contact.whatsapp.isBlank() && contact.phone.isNotBlank() &&
                        !com.tertiaryinfotech.tapcard.util.PhoneNumber.isLikelyLandline(contact.phone, vm.settings.countryCode)
                    ) {
                        {
                            TextButton(onClick = { edit { it.copy(whatsapp = it.phone.trim()) } }) {
                                Text("Same as mobile", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else null,
                ) { v -> edit { it.copy(whatsapp = v) } }
                Field("LinkedIn", details.linkedin, Icons.Filled.Link, KeyboardType.Uri) { v -> editDetails { it.copy(linkedin = v) } }
                Field("Address", contact.address, Icons.Filled.LocationOn, singleLine = false) { v -> edit { it.copy(address = v) } }
            }

            FormSection("Categories") {
                // Every category, plus any this contact has that the list doesn't.
                val options = vm.contactTags + contact.tagList.filter { tag -> vm.contactTags.none { ContactTags.same(it, tag) } }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.forEach { tag ->
                        TagChip(tag, selected = contact.hasTag(tag)) {
                            edit { c ->
                                if (c.hasTag(tag)) c.withTags(c.tagList.filterNot { ContactTags.same(it, tag) })
                                else c.withTags(c.tagList + tag)
                            }
                        }
                    }
                    TagChip("New", selected = false, icon = NewChipIcon) { addingTag = true }
                }
            }

            if (saved) {
                val opportunities = Opportunities.sorted(vm.tasks.filter { it.contactId == contact.id })
                FormSection("Opportunities") {
                    // Swipe a row left to delete it.
                    opportunities.forEach { task ->
                        key(task.id) {
                            SwipeToDelete(RoundedCornerShape(16.dp), onDelete = { vm.removeTask(task) }) {
                                OpportunityCard(
                                    task,
                                    contactName = null,
                                    onToggle = { vm.toggleTask(task) },
                                    onEdit = { editingTask = OpportunityForm(task, listen = false) },
                                    onDelete = null,
                                )
                            }
                        }
                    }
                    VoiceActionButton("Say an opportunity", Icons.Filled.Mic) {
                        editingTask = OpportunityForm(Task(contactId = contact.id), listen = true)
                    }
                }

                // Upcoming first (soonest first), then past ones (latest first).
                val now = java.time.Instant.now()
                val (past, upcoming) = vm.appointments.filter { it.isWith(contact) }
                    .partition { a -> runCatching { java.time.Instant.parse(a.endAt).isBefore(now) }.getOrDefault(false) }
                val appointments = upcoming.sortedBy { it.startAt } + past.sortedByDescending { it.startAt }
                FormSection("Appointments") {
                    appointments.forEach { appt ->
                        key(appt.id) {
                            SwipeToDelete(RoundedCornerShape(14.dp), onDelete = { vm.removeAppointment(appt) }) {
                                AppointmentLine(appt) { editingAppt = AppointmentForm(appt, listen = false) }
                            }
                        }
                    }
                    VoiceActionButton("Set an appointment", Icons.Filled.CalendarMonth) {
                        editingAppt = AppointmentForm(newAppointment(java.time.LocalDate.now()), listen = true)
                    }
                }
            }

            FormSection("Notes") {
                OutlinedTextField(
                    value = details.opportunities,
                    onValueChange = { v -> editDetails { it.copy(opportunities = v) } },
                    placeholder = { Text("Anything to remember about this contact") },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (details.history.isNotEmpty()) {
                    Text(
                        details.history.joinToString("\n"),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Save",
                loading = vm.isSaving,
                enabled = contact.name.isNotBlank(),
            ) { vm.saveContactForm() }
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

    editingTask?.let { form ->
        OpportunityEditor(vm, form.task, listen = form.listen, fixedContact = contact, onDismiss = { editingTask = null })
    }
    editingAppt?.let { form ->
        AppointmentEditor(vm, form.appointment, listen = form.listen, fixedContact = contact, onDismiss = { editingAppt = null })
    }

    if (addingTag) {
        NameDialog("New category", initial = "", confirm = "Add", onDismiss = { addingTag = false }) { name ->
            addingTag = false
            vm.addTag(name)?.let { tag -> edit { c -> if (c.hasTag(tag)) c else c.withTags(c.tagList + tag) } }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${contact.displayName}?") },
            text = { Text("This removes the contact and its card photo, here and on the web.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteContact(contact)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    if (viewingPhoto) shownPhoto?.let { PhotoViewer(it) { viewingPhoto = false } }
}

/** "seatown.com" → https://seatown.com; null when it isn't a web address. */
internal fun webUrl(raw: String): String? {
    val text = raw.trim()
    if (!text.contains(".") || text.contains(" ")) return null
    val full = if (text.lowercase().startsWith("http")) text else "https://$text"
    val host = runCatching { android.net.Uri.parse(full).host }.getOrNull() ?: return null
    return if (host.contains(".")) full else null
}

/**
 * "Update from a photo or screenshot": take a photo (full frame, like a
 * signature photo), choose a screenshot, or paste one; read with the
 * signature reader and merged into the open form. A line below says what changed.
 */
@Composable
private fun PictureUpdateRow(vm: CardViewModel) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var clipboardHasImage by remember { mutableStateOf(false) }
    val takePhoto = rememberSignaturePhoto(vm, onTaken = vm::updateContactFromPicture)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.updateContactFromPicture(uri)
    }
    val reading = vm.isReadingContactPicture

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandBlue.copy(alpha = 0.10f))
                    .border(1.dp, BrandBlue.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .tappable {
                        if (!reading) {
                            clipboardHasImage = clipboardHasImage(context)
                            menuOpen = true
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (reading) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = BrandBlue, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.Screenshot, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (reading) "Reading the picture…" else "Update from a photo or screenshot",
                        color = BrandBlue,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                    )
                    Text("Fills in a new email, phone or other details", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Take a photo") },
                    leadingIcon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                    onClick = { menuOpen = false; takePhoto() },
                )
                DropdownMenuItem(
                    text = { Text("Choose a screenshot") },
                    leadingIcon = { Icon(Icons.Filled.Screenshot, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
                if (clipboardHasImage) {
                    DropdownMenuItem(
                        text = { Text("Paste") },
                        leadingIcon = { Icon(Icons.Filled.ContentPaste, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            clipboardImageUri(context)?.let(vm::updateContactFromPicture)
                        },
                    )
                }
            }
        }
        vm.contactPictureNote?.let { note ->
            Text(note, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp),
    )
}

/** "Already in your contacts": what the scan adds, and a way out when the match is wrong. */
@Composable
private fun MergeBanner(merge: ContactMerge, hasPhoto: Boolean, onKeepSeparate: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(BrandBlue.copy(alpha = 0.08f))
            .border(1.dp, BrandBlue.copy(alpha = 0.3f), RoundedCornerShape(Radius.md))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.HowToReg, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (merge.isLead) "${merge.match.displayName} is already in your leads"
                else "${merge.match.displayName} is already in your contacts",
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(mergeSummary(merge, hasPhoto), fontSize = 12.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "Save as a new contact instead",
            color = BrandBlue,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .tappable(onKeepSeparate)
                .padding(vertical = 4.dp),
        )
    }
}

internal fun mergeSummary(merge: ContactMerge, hasPhoto: Boolean): String {
    // "Opportunities" is the notes' free text (the form calls it Notes).
    val parts = merge.changes.map { if (it == "Opportunities") "notes" else it }.toMutableList()
    if (hasPhoto) parts += "card photo"
    val target = if (merge.isLead) "Saving moves the lead to Contacts" else "Saving updates the contact"
    if (parts.isEmpty()) return "Nothing new on this card. $target unchanged."
    val list = when (parts.size) {
        1 -> parts[0]
        2 -> "${parts[0]} and ${parts[1]}"
        else -> parts.dropLast(1).joinToString(", ") + ", and " + parts.last()
    }
    val kept = if (merge.changes.isEmpty()) "" else " The old details are listed under Notes."
    return "$target with the new $list.$kept"
}

@Composable
private fun FormSection(label: String, content: @Composable ColumnScope.() -> Unit) {
    SectionLabel(label)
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
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
    focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Field(
    label: String,
    value: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = trailing,
        singleLine = singleLine,
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The card photo full screen: pinch to zoom, drag to pan, double-tap to reset. */
@Composable
private fun PhotoViewer(bitmap: Bitmap, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale == 1f) Offset.Zero else offset + pan
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Image(
                bitmap.asImageBitmap(),
                contentDescription = "Business card",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            scale = 1f
                            offset = Offset.Zero
                        })
                    }
                    .transformable(state)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .tappable(onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }
        }
    }
}
