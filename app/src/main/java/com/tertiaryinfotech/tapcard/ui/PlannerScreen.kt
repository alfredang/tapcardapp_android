package com.tertiaryinfotech.tapcard.ui

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tertiaryinfotech.tapcard.model.Appointment
import com.tertiaryinfotech.tapcard.model.Task
import com.tertiaryinfotech.tapcard.model.Opportunities
import com.tertiaryinfotech.tapcard.model.appointmentStatusLabel
import com.tertiaryinfotech.tapcard.vm.VoiceRequest
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlueDeep
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.vm.CardViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal val DoneGreen = Color(0xFF059669)
internal val OverdueRed = Color(0xFFDC2626)
private val TodayAccent = Color(0xFF2563EB)

// Each appointment gets a stable colour from its name, so the list reads with
// variety instead of a wall of identical purple blocks.
private val ApptPalette = listOf(
    Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFFDB2777), Color(0xFFEA580C),
    Color(0xFF059669), Color(0xFF0891B2), Color(0xFFD97706), Color(0xFF4F46E5),
)

private fun apptColor(seed: String): Color =
    ApptPalette[kotlin.math.abs(seed.hashCode()) % ApptPalette.size]

@Composable
fun PlannerScreen(vm: CardViewModel) {
    if (!vm.isAuthenticated) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp, vertical = 20.dp)) {
            TabHeader(vm, "Planner")
            SignedOutState(
                icon = Icons.Filled.EventNote,
                title = "Plan your follow-ups",
                message = "Sign in to keep opportunities and appointments synced across your devices.",
                onSignIn = vm::openAuth,
            )
        }
        return
    }

    var section by rememberSaveable { mutableStateOf(PlannerSection.OPPORTUNITIES) }
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var filterTag by remember { mutableStateOf<String?>(null) }
    var editingTask by remember { mutableStateOf<OpportunityForm?>(null) }
    var editingAppt by remember { mutableStateOf<AppointmentForm?>(null) }
    var taskToDelete by remember { mutableStateOf<Task?>(null) }
    var apptToDelete by remember { mutableStateOf<Appointment?>(null) }

    fun add(listen: Boolean) {
        if (section == PlannerSection.OPPORTUNITIES) editingTask = OpportunityForm(Task(), listen)
        else editingAppt = AppointmentForm(newAppointment(selected), listen)
    }

    // A launcher shortcut: open the form, already listening.
    LaunchedEffect(vm.voiceRequest) {
        when (vm.voiceRequest) {
            VoiceRequest.OPPORTUNITY -> {
                section = PlannerSection.OPPORTUNITIES
                editingTask = OpportunityForm(Task(), listen = true)
            }
            VoiceRequest.APPOINTMENT -> {
                section = PlannerSection.APPOINTMENTS
                editingAppt = AppointmentForm(newAppointment(LocalDate.now()), listen = true)
            }
            null -> Unit
        }
        vm.voiceRequest = null
    }

    val tasks = vm.tasks
    val appts = vm.appointments
    val tagsInUse = remember(tasks) {
        val seen = HashSet<String>()
        tasks.flatMap { it.tagList }.filter { seen.add(it.lowercase()) }
    }
    val activeTag = filterTag?.takeIf { t -> tagsInUse.any { it.equals(t, ignoreCase = true) } }
    val shownTasks = remember(tasks, activeTag) {
        Opportunities.sorted(tasks).filter { activeTag == null || it.hasTag(activeTag) }
    }
    val apptsByDate = remember(appts) { appts.groupBy { localDateOf(it.startAt) } }
    val dayAppts = apptsByDate[selected].orEmpty().sortedBy { it.startAt }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(20.dp))
                TabHeader(vm, "Planner", "Opportunities and appointments, by voice") {
                    IconButton(onClick = { add(listen = false) }) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = if (section == PlannerSection.OPPORTUNITIES) "Add an opportunity" else "Add an appointment",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                SectionSwitch(section) { section = it }
                Spacer(Modifier.height(12.dp))
                if (section == PlannerSection.OPPORTUNITIES && tagsInUse.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TagChip("All", selected = activeTag == null, count = tasks.size) { filterTag = null }
                        tagsInUse.forEach { tag ->
                            TagChip(tag, selected = activeTag.equals(tag, ignoreCase = true), count = tasks.count { it.hasTag(tag) }) {
                                filterTag = if (activeTag.equals(tag, ignoreCase = true)) null else tag
                            }
                        }
                    }
                }
                if (section == PlannerSection.APPOINTMENTS) {
                    MonthCalendar(
                        month = currentMonth,
                        selected = selected,
                        datesWithAppts = apptsByDate.keys,
                        onPrev = { currentMonth = currentMonth.minusMonths(1) },
                        onNext = { currentMonth = currentMonth.plusMonths(1) },
                        onSelect = { selected = it },
                    )
                    Spacer(Modifier.height(14.dp))
                    DayHeader(selected)
                    Spacer(Modifier.height(10.dp))
                }
            }

            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (section == PlannerSection.OPPORTUNITIES) {
                    if (vm.isPlannerLoading && tasks.isEmpty()) {
                        item { Text("Loading…", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else if (tasks.isEmpty()) {
                        item {
                            PlannerEmpty(
                                Icons.Filled.Lightbulb,
                                "No opportunities yet",
                                "Tap the mic and say what you'd like to pursue, e.g. “Explore Copilot training and projects with Natalie Oh, high priority”.",
                            )
                        }
                    }
                    // Swipe left deletes; the ✕ still asks first.
                    items(shownTasks, key = { "t-${it.id}" }) { task ->
                        SwipeToDelete(RoundedCornerShape(16.dp), onDelete = { vm.removeTask(task) }) {
                            OpportunityCard(
                                task,
                                contactName = vm.contact(task.contactId)?.displayName,
                                onToggle = { vm.toggleTask(task) },
                                onEdit = { editingTask = OpportunityForm(task, listen = false) },
                                onDelete = { taskToDelete = task },
                            )
                        }
                    }
                } else {
                    if (dayAppts.isEmpty()) {
                        item {
                            Text(
                                if (appts.isEmpty()) "No appointments yet. Tap the mic and say who and when, e.g. “Meet Natalie Oh next Tuesday at 3pm for an hour about Copilot training”."
                                else "Nothing scheduled for this day.",
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 2.dp, bottom = 4.dp),
                            )
                        }
                    } else {
                        item { GroupHeader("Appointments", dayAppts.size) }
                        items(dayAppts, key = { "a-${it.id}" }) { appt ->
                            SwipeToDelete(RoundedCornerShape(16.dp), onDelete = { vm.removeAppointment(appt) }) {
                                AgendaAppointment(
                                    appt,
                                    contactName = vm.contact(appt.contactId)?.displayName,
                                    onEdit = { editingAppt = AppointmentForm(appt, listen = false) },
                                    onDelete = { apptToDelete = appt },
                                )
                            }
                        }
                    }
                }
            }
        }

        // The big mic: a new opportunity or appointment, by voice.
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .size(66.dp)
                .shadow(14.dp, CircleShape, spotColor = BrandBlue, ambientColor = BrandBlue)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(BrandBlue, BrandBlueDeep)))
                .clickable { add(listen = true) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Mic,
                contentDescription = if (section == PlannerSection.OPPORTUNITIES) "Say an opportunity" else "Say an appointment",
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
    }

    editingTask?.let { form ->
        OpportunityEditor(vm, form.task, listen = form.listen, fixedContact = null, onDismiss = { editingTask = null })
    }
    editingAppt?.let { form ->
        AppointmentEditor(vm, form.appointment, listen = form.listen, fixedContact = null, onDismiss = { editingAppt = null })
    }
    taskToDelete?.let { task ->
        ConfirmDeleteDialog(
            title = "Delete opportunity?",
            message = "“${task.title}” will be permanently removed.",
            onDismiss = { taskToDelete = null },
            onConfirm = { taskToDelete = null; vm.removeTask(task) },
        )
    }
    apptToDelete?.let { appt ->
        ConfirmDeleteDialog(
            title = "Delete appointment?",
            message = "“${appt.name}” will be permanently removed.",
            onDismiss = { apptToDelete = null },
            onConfirm = { apptToDelete = null; vm.removeAppointment(appt) },
        )
    }
}

private enum class PlannerSection(val label: String) { OPPORTUNITIES("Opportunities"), APPOINTMENTS("Appointments") }

/** What a form opens with: the record, and whether it starts listening. */
internal data class OpportunityForm(val task: Task, val listen: Boolean)
internal data class AppointmentForm(val appointment: Appointment, val listen: Boolean)

/** A new appointment: the next full hour on [day] (today: from now), for an hour, confirmed. */
internal fun newAppointment(day: LocalDate): Appointment {
    val now = LocalDateTime.now()
    val nextHour = now.withMinute(0).withSecond(0).withNano(0).plusHours(1)
    val start = if (day == now.toLocalDate() || day.isBefore(now.toLocalDate())) nextHour else day.atTime(9, 0)
    val zone = ZoneId.systemDefault()
    return Appointment(
        startAt = start.atZone(zone).toInstant().toString(),
        endAt = start.plusHours(1).atZone(zone).toInstant().toString(),
        status = "CONFIRMED",
    )
}

@Composable
private fun SectionSwitch(section: PlannerSection, onSelect: (PlannerSection) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
    ) {
        PlannerSection.entries.forEach { s ->
            val active = s == section
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onSelect(s) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s.label,
                    fontSize = 14.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) BrandBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlannerEmpty(icon: ImageVector, title: String, message: String) {
    Column(
        Modifier.fillMaxWidth().padding(top = 40.dp, start = 20.dp, end = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(message, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ConfirmDeleteDialog(title: String, message: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(62.dp).clip(CircleShape).background(OverdueRed.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = OverdueRed, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(
                title,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .shadow(10.dp, RoundedCornerShape(16.dp), spotColor = OverdueRed, ambientColor = OverdueRed)
                    .clip(RoundedCornerShape(16.dp))
                    .background(OverdueRed)
                    .clickable(onClick = onConfirm)
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Delete", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun GroupHeader(text: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 8.dp)) {
        Text(
            text.uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 7.dp, vertical = 1.dp),
        ) {
            Text("$count", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ─── Appointments ────────────────────────────────────────────────────────────────
@Composable
private fun MonthCalendar(
    month: YearMonth,
    selected: LocalDate,
    datesWithAppts: Set<LocalDate>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            NavArrow(Icons.Filled.ChevronLeft, "Previous month", onPrev)
            Text(month.format(monthYearFmt), fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
            NavArrow(Icons.Filled.ChevronRight, "Next month", onNext)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(2.dp))
        val leading = month.atDay(1).dayOfWeek.value - 1 // Monday = 0
        val daysInMonth = month.lengthOfMonth()
        val rows = (leading + daysInMonth + 6) / 7
        Column {
            for (row in 0 until rows) {
                Row(Modifier.fillMaxWidth()) {
                    for (col in 0..6) {
                        val dayNum = row * 7 + col - leading + 1
                        Box(Modifier.weight(1f).aspectRatio(1.35f), contentAlignment = Alignment.Center) {
                            if (dayNum in 1..daysInMonth) {
                                val date = month.atDay(dayNum)
                                DayCell(
                                    day = dayNum,
                                    isToday = date == today,
                                    isSelected = date == selected,
                                    hasAppt = date in datesWithAppts,
                                    onClick = { onSelect(date) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavArrow(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = desc, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DayCell(day: Int, isToday: Boolean, isSelected: Boolean, hasAppt: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxSize().clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isSelected) BrandBlue else Color.Transparent)
                .then(if (isToday && !isSelected) Modifier.border(1.5.dp, BrandBlue, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                day.toString(),
                fontSize = 13.sp,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                color = when {
                    isSelected -> Color.White
                    isToday -> BrandBlue
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
        }
        // Small dot marks days that have appointments or tasks — overlaid so it doesn't
        // grow the cell height. Hidden on the selected day (its fill already stands out,
        // and the dot underneath would read as a map pin).
        if (hasAppt && !isSelected) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(BrandBlue.copy(alpha = 0.6f)),
            )
        }
    }
}

/** Opens the device calendar (Google/Samsung/etc.) pre-filled with this appointment. */
private fun addAppointmentToCalendar(context: Context, appt: Appointment) {
    val start = runCatching { Instant.parse(appt.startAt).toEpochMilli() }.getOrNull()
    val end = runCatching { Instant.parse(appt.endAt).toEpochMilli() }.getOrNull()
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, appt.name)
        if (start != null) putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        if (end != null) putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
        if (!appt.notes.isNullOrBlank()) putExtra(CalendarContract.Events.DESCRIPTION, appt.notes)
        if (!appt.email.isNullOrBlank()) putExtra(Intent.EXTRA_EMAIL, appt.email)
    }
    runCatching { context.startActivity(intent) }
        .onFailure { toast(context, "No calendar app found") }
}

@Composable
private fun AgendaAppointment(appt: Appointment, contactName: String?, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val color = apptColor(appt.name.ifBlank { appt.id })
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
        // Leading time tile (like a calendar event chip).
        Column(
            Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(color.copy(alpha = 0.12f))
                .padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(formatHm(appt.startAt), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color)
            Text(formatAmPm(appt.startAt), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color, letterSpacing = 0.5.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                appt.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${formatTime(appt.startAt)} – ${formatTime(appt.endAt)}",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (contactName != null && !contactName.equals(appt.name, ignoreCase = true)) {
                Spacer(Modifier.height(2.dp))
                Text("With $contactName", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = BrandBlue, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (appt.status != "CONFIRMED") {
                Spacer(Modifier.height(2.dp))
                Text(appointmentStatusLabel(appt.status), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (appt.status == "CANCELLED") OverdueRed else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!appt.email.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(appt.email!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!appt.notes.isNullOrBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(appt.notes!!, fontSize = 12.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(4.dp))
        Box(
            Modifier.size(30.dp).clip(CircleShape).clickable { addAppointmentToCalendar(context, appt) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.EventAvailable, contentDescription = "Add to calendar", tint = BrandBlue.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
        }
        DeleteButton(onDelete)
    }
}

@Composable
private fun DayHeader(date: LocalDate) {
    val isToday = date == LocalDate.now()
    Text(
        dayHeaderLabel(date).uppercase(),
        color = if (isToday) TodayAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun DeleteButton(onDelete: () -> Unit) {
    Box(Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.Close, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), modifier = Modifier.size(17.dp))
    }
}

@Composable
internal fun DialogHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(BrandBlue.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
internal fun PickerButton(label: String, value: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = BrandBlue, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
internal fun PlannerField(label: String, value: String, keyboardType: KeyboardType, singleLine: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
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

// ─── Date helpers ────────────────────────────────────────────────────────────────
private val hmFmt = DateTimeFormatter.ofPattern("h:mm")
private val amPmFmt = DateTimeFormatter.ofPattern("a")
private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
private val localDateFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val dayHeaderFmt = DateTimeFormatter.ofPattern("EEEE, d MMM")
private val shortDateFmt = DateTimeFormatter.ofPattern("EEE, d MMM")
private val monthYearFmt = DateTimeFormatter.ofPattern("MMMM yyyy")

internal fun zoned(iso: String) = Instant.parse(iso).atZone(ZoneId.systemDefault())
private fun localDateOf(iso: String): LocalDate = runCatching { zoned(iso).toLocalDate() }.getOrDefault(LocalDate.now())
private fun formatHm(iso: String): String = runCatching { zoned(iso).format(hmFmt) }.getOrDefault("")
private fun formatAmPm(iso: String): String = runCatching { zoned(iso).format(amPmFmt) }.getOrDefault("")
internal fun formatTime(iso: String): String = runCatching { zoned(iso).format(timeFmt) }.getOrDefault("")
internal fun formatLocalDate(d: LocalDate): String = d.format(localDateFmt)
internal fun formatLocalTime(t: LocalTime): String = t.format(timeFmt)
internal fun toIso(date: LocalDate, time: LocalTime): String =
    date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toString()

private fun dayHeaderLabel(date: LocalDate): String {
    val today = LocalDate.now()
    val datePart = date.format(shortDateFmt) // e.g. "Tue, 14 Jul"
    return when (date) {
        today -> "Today · $datePart"
        today.plusDays(1) -> "Tomorrow · $datePart"
        today.minusDays(1) -> "Yesterday · $datePart"
        else -> date.format(dayHeaderFmt)
    }
}

/** Returns (friendly label, isOverdue) for a task due date, or null when unset. */
internal fun dueLabel(iso: String?, done: Boolean): Pair<String, Boolean>? {
    if (iso.isNullOrBlank()) return null
    val dt = runCatching { zoned(iso) }.getOrNull() ?: return null
    val date = dt.toLocalDate()
    val today = LocalDate.now()
    val time = dt.format(timeFmt)
    val overdue = !done && dt.toInstant().isBefore(Instant.now())
    val label = when {
        date == today -> "Today · $time"
        date == today.plusDays(1) -> "Tomorrow · $time"
        else -> dt.format(shortDateFmt)
    }
    return label to overdue
}

// ─── Themed Material 3 date + time pickers ───────────────────────────────────────
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.utcToLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** Material 3 calendar dialog. Days before [minDate] are greyed out and unselectable. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatePickerModal(
    initial: LocalDate,
    minDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val minMillis = minDate.toUtcMillis()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (if (initial.isBefore(minDate)) minDate else initial).toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= minMillis
            override fun isSelectableYear(year: Int) = year >= minDate.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onConfirm(it.utcToLocalDate()) }
                onDismiss()
            }) { Text("Done", color = BrandBlue, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) } },
    ) {
        DatePicker(
            state = state,
            title = null,
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface,
                selectedDayContainerColor = BrandBlue,
                todayDateBorderColor = BrandBlue,
                todayContentColor = BrandBlue,
            ),
        )
    }
}

/** Material 3 clock dialog, wrapped in a themed rounded surface. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePickerModal(
    title: String,
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = false)
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    title,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        selectorColor = BrandBlue,
                        timeSelectorSelectedContainerColor = BrandBlue.copy(alpha = 0.15f),
                        timeSelectorSelectedContentColor = BrandBlue,
                        periodSelectorSelectedContainerColor = BrandBlue.copy(alpha = 0.15f),
                        periodSelectorSelectedContentColor = BrandBlue,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = {
                        onConfirm(LocalTime.of(state.hour, state.minute))
                        onDismiss()
                    }) { Text("Done", color = BrandBlue, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/** True when the given day + time is earlier than right now (used to reject past selections). */
internal fun isPast(date: LocalDate, time: LocalTime): Boolean =
    LocalDateTime.of(date, time).isBefore(LocalDateTime.now())

/** A sensible default start for a new appointment: now rounded up to the next half hour. */
private fun nextHalfHour(): LocalTime {
    val now = LocalTime.now().withSecond(0).withNano(0)
    val add = (30 - now.minute % 30) % 30
    return now.plusMinutes(if (add == 0) 30L else add.toLong())
}

internal fun toast(context: Context, msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
