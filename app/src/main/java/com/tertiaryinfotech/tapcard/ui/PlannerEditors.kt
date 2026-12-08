package com.tertiaryinfotech.tapcard.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tertiaryinfotech.tapcard.model.Appointment
import com.tertiaryinfotech.tapcard.model.AppointmentStatuses
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.Opportunities
import com.tertiaryinfotech.tapcard.model.Task
import com.tertiaryinfotech.tapcard.model.appointmentStatusLabel
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.util.VoiceCommandParser
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** HIGH red, MEDIUM amber, LOW slate. */
internal fun priorityColor(p: String): Color = when (p) {
    "HIGH" -> Color(0xFFDC2626)
    "LOW" -> Color(0xFF64748B)
    else -> Color(0xFFD97706)
}

// ─── Rows ───────────────────────────────────────────────────────────────────────

/**
 * Swipe a row left to delete it: a red band with a trash icon shows under the
 * row as it slides. [onDelete] removes it (the view model drops it at once and
 * puts it back, with an alert, if the server refuses), so the box itself never
 * stays dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SwipeToDelete(
    shape: Shape,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) onDelete()
            false
        },
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(SwipeDeleteRed)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color.White)
            }
        },
    ) { content() }
}

private val SwipeDeleteRed = Color(0xFFDC2626)

/** An opportunity in a list: done circle, title, priority, contact, due date and tags. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OpportunityCard(
    task: Task,
    contactName: String?,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val accent = priorityColor(task.priorityLevel)
    val checkScale by animateFloatAsState(if (task.isDone) 1f else 0f, label = "check")
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(16.dp), spotColor = Color.Black.copy(alpha = 0.05f), ambientColor = Color.Black.copy(alpha = 0.03f))
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .clickable(onClick = onEdit)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (task.isDone) DoneGreen else Color.Transparent)
                .border(2.dp, if (task.isDone) DoneGreen else MaterialTheme.colorScheme.outline, CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, contentDescription = "Done", tint = Color.White, modifier = Modifier.size((15 * checkScale).dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                task.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Pill(Opportunities.priorityLabel(task.priorityLevel), accent)
                if (contactName != null) Pill(contactName, BrandBlue, Icons.Filled.Person)
                dueLabel(task.dueAt, task.isDone)?.let { (label, overdue) ->
                    Pill(if (overdue) "$label · overdue" else label, if (overdue) OverdueRed else MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.Schedule)
                }
                task.tagList.forEach { Pill("#$it", MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (onDelete != null) {
            Box(Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(17.dp))
            }
        }
    }
}

/** An appointment in a contact's list: when, how long, what about. */
@Composable
internal fun AppointmentLine(appt: Appointment, onEdit: () -> Unit) {
    val start = runCatching { zoned(appt.startAt) }.getOrNull()
    val end = runCatching { zoned(appt.endAt) }.getOrNull()
    val past = end?.toInstant()?.isBefore(java.time.Instant.now()) == true
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (past) 0.5f else 1f))
            .clickable(onClick = onEdit)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = if (past) MaterialTheme.colorScheme.onSurfaceVariant else BrandBlue, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                start?.format(java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM · h:mm a")) ?: "",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val minutes = if (start != null && end != null) Duration.between(start, end).toMinutes() else 0
            val sub = listOfNotNull(
                durationLabel(minutes.toInt()).takeIf { minutes > 0 },
                appointmentStatusLabel(appt.status).takeIf { appt.status != "CONFIRMED" },
                appt.notes?.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (sub.isNotEmpty()) {
                Text(sub, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** The ✕ in a text field: clears it. */
@Composable
private fun ClearButton(onClear: () -> Unit) {
    IconButton(onClick = onClear) {
        Icon(Icons.Filled.Clear, contentDescription = "Clear", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Pill(text: String, color: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
        }
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal fun durationLabel(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

// ─── Editors ────────────────────────────────────────────────────────────────────

/**
 * Add or edit an opportunity. Voice first: it can open already listening,
 * and what's said fills the title, contact, priority, tags and due date.
 * [fixedContact] (from a contact's form) links it to that person.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OpportunityEditor(
    vm: CardViewModel,
    initial: Task,
    listen: Boolean,
    fixedContact: Contact?,
    onDismiss: () -> Unit,
) {
    var task by remember { mutableStateOf(if (fixedContact != null) initial.copy(contactId = fixedContact.id) else initial) }
    val initialDue = initial.dueAt?.let { runCatching { zoned(it).toLocalDate() }.getOrNull() }
    var hasDue by remember { mutableStateOf(initialDue != null) }
    var dueDate by remember { mutableStateOf(initialDue ?: LocalDate.now().plusDays(7)) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingContact by remember { mutableStateOf(false) }
    var addingTag by remember { mutableStateOf(false) }
    val speech = rememberSpeechInput()

    LaunchedEffect(speech.phase) {
        if (speech.phase == SpeechInput.Phase.FINISHED && speech.transcript.isNotBlank()) {
            val r = VoiceCommandParser.opportunity(speech.transcript, vm.contacts, vm.opportunityTags)
            var next = task.copy(priority = r.priority)
            if (r.title.isNotBlank()) next = next.copy(title = r.title)
            if (r.tags.isNotEmpty()) next = next.withTags(r.tags)
            if (fixedContact == null && r.contactId != null) next = next.copy(contactId = r.contactId)
            task = next
            r.due?.let { hasDue = true; dueDate = it.toLocalDate() }
        }
    }

    val tagOptions = vm.opportunityTags + task.tagList.filter { t -> vm.opportunityTags.none { it.equals(t, ignoreCase = true) } }
    val contact = fixedContact ?: vm.contact(task.contactId)

    EditorScaffold(
        title = if (task.id.isBlank()) "New opportunity" else "Opportunity",
        saving = vm.isSaving,
        onCancel = onDismiss,
        onSave = {
            val due = if (hasDue) toIso(dueDate, LocalTime.of(9, 0)) else null
            vm.saveOpportunity(task.copy(dueAt = due), onDismiss)
        },
    ) {
        VoiceInputCard(speech, "Say it, e.g. “Explore Copilot training and projects, high priority”.", autoStart = listen)

        EditorSection("Opportunity") {
            OutlinedTextField(
                value = task.title,
                onValueChange = { v -> task = task.copy(title = v) },
                placeholder = { Text("What's the opportunity?") },
                // ✕ clears a wrong dictation (and its transcript) to say it again.
                trailingIcon = if (task.title.isNotEmpty()) {
                    { ClearButton { task = task.copy(title = ""); speech.clear() } }
                } else {
                    null
                },
                minLines = 1,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = editorFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        EditorSection("Contact") {
            ContactRow(contact, fixed = fixedContact != null) { pickingContact = true }
        }

        EditorSection("Priority") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Opportunities.priorities.forEach { p ->
                    val active = task.priorityLevel == p
                    val c = priorityColor(p)
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) c.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.5.dp, if (active) c else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { task = task.copy(priority = p) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(Opportunities.priorityLabel(p), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (active) c else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        EditorSection("Tags") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tagOptions.forEach { tag ->
                    TagChip(tag, selected = task.hasTag(tag)) {
                        task = if (task.hasTag(tag)) task.withTags(task.tagList.filterNot { it.equals(tag, ignoreCase = true) })
                        else task.withTags(task.tagList + tag)
                    }
                }
                TagChip("New", selected = false, icon = NewChipIcon) { addingTag = true }
            }
        }

        EditorSection("Due") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Due date", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Switch(checked = hasDue, onCheckedChange = { hasDue = it }, colors = SwitchDefaults.colors(checkedTrackColor = BrandBlue))
            }
            if (hasDue) PickerButton("Due", formatLocalDate(dueDate), Icons.Filled.CalendarMonth) { pickingDate = true }
        }

        if (task.id.isNotBlank()) {
            EditorSection("Status") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Done", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Switch(
                        checked = task.isDone,
                        onCheckedChange = { task = task.copy(status = if (it) "DONE" else "TODO") },
                        colors = SwitchDefaults.colors(checkedTrackColor = DoneGreen),
                    )
                }
            }
        }
    }

    if (pickingDate) {
        DatePickerModal(initial = dueDate, onDismiss = { pickingDate = false }) { dueDate = it }
    }
    if (pickingContact) {
        ContactPickerDialog(vm.contacts, onDismiss = { pickingContact = false }) { picked ->
            pickingContact = false
            task = task.copy(contactId = picked?.id)
        }
    }
    if (addingTag) {
        NameDialog("New tag", initial = "", confirm = "Add", onDismiss = { addingTag = false }) { name ->
            addingTag = false
            val tag = name.trim().take(30)
            if (tag.isNotEmpty() && !task.hasTag(tag)) task = task.withTags(task.tagList + tag)
        }
    }
}

/**
 * Book or edit an appointment with a contact. Speak who, when, how long and
 * what about; durations are one tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppointmentEditor(
    vm: CardViewModel,
    initial: Appointment,
    listen: Boolean,
    fixedContact: Contact?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val startDt = runCatching { zoned(initial.startAt).toLocalDateTime() }.getOrNull()
        ?: LocalDateTime.now().withMinute(0).withSecond(0).withNano(0).plusHours(1)
    val endDt = runCatching { zoned(initial.endAt).toLocalDateTime() }.getOrNull() ?: startDt.plusHours(1)

    var appt by remember {
        mutableStateOf(
            if (fixedContact != null) {
                initial.copy(contactId = fixedContact.id, name = fixedContact.displayName, email = fixedContact.email.ifBlank { initial.email })
            } else {
                initial
            },
        )
    }
    var date by remember { mutableStateOf(startDt.toLocalDate()) }
    var time by remember { mutableStateOf(startDt.toLocalTime()) }
    var minutes by remember { mutableIntStateOf(Duration.between(startDt, endDt).toMinutes().toInt().coerceIn(5, 24 * 60)) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var pickingContact by remember { mutableStateOf(false) }
    val speech = rememberSpeechInput()

    fun link(contact: Contact?) {
        appt = if (contact != null) {
            appt.copy(contactId = contact.id, name = contact.displayName, email = contact.email.ifBlank { null })
        } else {
            appt.copy(contactId = null)
        }
    }

    LaunchedEffect(speech.phase) {
        if (speech.phase == SpeechInput.Phase.FINISHED && speech.transcript.isNotBlank()) {
            val r = VoiceCommandParser.appointment(speech.transcript, vm.contacts)
            if (fixedContact == null) vm.contact(r.contactId)?.let { link(it) }
            r.start?.let { date = it.toLocalDate(); time = it.toLocalTime() }
            minutes = r.minutes
            if (r.topic.isNotBlank()) appt = appt.copy(notes = r.topic)
        }
    }

    val contact = fixedContact ?: vm.contact(appt.contactId)
    val end = date.atTime(time).plusMinutes(minutes.toLong())

    EditorScaffold(
        title = if (appt.id.isBlank()) "Set appointment" else "Appointment",
        saving = vm.isSaving,
        onCancel = onDismiss,
        onSave = {
            val start = date.atTime(time)
            if (appt.id.isBlank() && start.isBefore(LocalDateTime.now())) {
                toast(context, "Pick a start time in the future")
                return@EditorScaffold
            }
            vm.saveAppointment(
                appt.copy(
                    startAt = start.atZone(zone).toInstant().toString(),
                    endAt = start.plusMinutes(minutes.toLong()).atZone(zone).toInstant().toString(),
                ),
                onDismiss,
            )
        },
    ) {
        VoiceInputCard(speech, "Say who and when, e.g. “Meet Natalie next Tuesday at 3pm for an hour about Copilot training”.", autoStart = listen)

        EditorSection("With") {
            ContactRow(contact, fixed = fixedContact != null) { pickingContact = true }
            if (contact == null) {
                PlannerField("Name (if not in Contacts)", appt.name, KeyboardType.Text) { v -> appt = appt.copy(name = v) }
            }
        }

        EditorSection("When") {
            PickerButton("Date", formatLocalDate(date), Icons.Filled.CalendarMonth) { pickingDate = true }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { PickerButton("Starts", formatLocalTime(time), Icons.Filled.Schedule) { pickingTime = true } }
                Box(Modifier.weight(1f)) { PickerButton("Ends", formatLocalTime(end.toLocalTime()), Icons.Filled.Schedule) { pickingTime = true } }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120).forEach { m ->
                    TagChip(durationLabel(m), selected = minutes == m) { minutes = m }
                }
            }
        }

        EditorSection("About") {
            OutlinedTextField(
                value = appt.notes.orEmpty(),
                onValueChange = { v -> appt = appt.copy(notes = v) },
                placeholder = { Text("What's it about? (optional)") },
                trailingIcon = if (!appt.notes.isNullOrEmpty()) {
                    { ClearButton { appt = appt.copy(notes = ""); speech.clear() } }
                } else {
                    null
                },
                minLines = 1,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                colors = editorFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppointmentStatuses.forEach { s ->
                    TagChip(appointmentStatusLabel(s), selected = appt.status == s) { appt = appt.copy(status = s) }
                }
            }
        }
    }

    if (pickingDate) {
        DatePickerModal(initial = date, onDismiss = { pickingDate = false }) { date = it }
    }
    if (pickingTime) {
        TimePickerModal("STARTS", time, onDismiss = { pickingTime = false }) { picked ->
            if (appt.id.isBlank() && isPast(date, picked)) toast(context, "Start time can't be in the past") else time = picked
        }
    }
    if (pickingContact) {
        ContactPickerDialog(vm.contacts, onDismiss = { pickingContact = false }) { picked ->
            pickingContact = false
            link(picked)
        }
    }
}

// ─── Shared pieces ──────────────────────────────────────────────────────────────

/** A full-screen form: Cancel · title · Save, then a scrolling body. */
@Composable
private fun EditorScaffold(
    title: String,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Text(
                        title,
                        modifier = Modifier.weight(1f),
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    TextButton(onClick = onSave, enabled = !saving) {
                        Text(if (saving) "Saving…" else "Save", color = BrandBlue, fontWeight = FontWeight.Bold)
                    }
                }
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.height(2.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun EditorSection(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        content()
    }
}

@Composable
private fun ContactRow(contact: Contact?, fixed: Boolean, onPick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(if (fixed) Modifier else Modifier.clickable(onClick = onPick))
            .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                contact?.displayName ?: "Choose a contact",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (contact == null) BrandBlue else MaterialTheme.colorScheme.onSurface,
            )
            if (contact != null && contact.subtitle.isNotBlank()) {
                Text(contact.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!fixed) Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Search your contacts and pick one (or none). */
@Composable
internal fun ContactPickerDialog(contacts: List<Contact>, onDismiss: () -> Unit, onPick: (Contact?) -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(contacts, query) {
        val q = query.trim()
        contacts
            .filter { q.isEmpty() || listOf(it.name, it.company, it.email).any { f -> f.contains(q, ignoreCase = true) } }
            .sortedBy { it.displayName.lowercase() }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DialogHeader(Icons.Filled.Person, "Choose a contact")
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search name, company or email") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = editorFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    PickerRow("No contact", null) { onPick(null) }
                }
                items(shown, key = { it.id }) { c ->
                    PickerRow(c.displayName, c.subtitle.ifBlank { null }) { onPick(c) }
                }
            }
            if (contacts.isEmpty()) {
                Text("No saved contacts yet.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PickerRow(title: String, subtitle: String?, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun editorFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    focusedBorderColor = Color.Transparent,
    unfocusedBorderColor = Color.Transparent,
)

/** A tappable "Say an opportunity" / "Set an appointment" button for the contact form. */
@Composable
internal fun VoiceActionButton(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, BrandBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BrandBlue)
    }
}
