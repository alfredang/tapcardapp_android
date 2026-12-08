package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.Contact
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month

/**
 * What was said, as an opportunity or an appointment, linked to one of the
 * user's contacts. Rules only (Android has no on-device model to lean on);
 * the same heuristics as the iOS `VoiceCommandParser`, with [DatePhrases] in
 * place of `NSDataDetector` for "next Tuesday at 3pm".
 */
object VoiceCommandParser {

    data class OpportunityResult(
        val title: String = "",
        val priority: String = "MEDIUM",
        val tags: List<String> = emptyList(),
        val contactId: String? = null,
        val due: LocalDateTime? = null,
    )

    data class AppointmentResult(
        val contactId: String? = null,
        val start: LocalDateTime? = null,
        val minutes: Int = 60,
        val topic: String = "",
    )

    private val IC = setOf(RegexOption.IGNORE_CASE)

    // ─── Opportunity ────────────────────────────────────────────────────────────

    fun opportunity(
        text: String,
        contacts: List<Contact>,
        knownTags: List<String>,
        now: LocalDateTime = LocalDateTime.now(),
    ): OpportunityResult {
        var title = text.trim()
        // Spoken framing, not part of the opportunity.
        title = title.replace(
            Regex("""^(please\s+)?((add|create|new|log|note|record)\s+(an?\s+|new\s+)?)?(opportunity|opportunities)\s*(to|for|:|-)?\s*""", IC),
            "",
        )
        title = title.replace(Regex("""^remind me to\s+""", IC), "")

        val lower = text.lowercase()
        // Low first: "not urgent" also says "urgent".
        val priority = when {
            Regex("""\b(low priority|not urgent|someday|whenever)\b""").containsMatchIn(lower) -> "LOW"
            Regex("""\b(urgent|urgently|high priority|top priority|important|asap)\b""").containsMatchIn(lower) -> "HIGH"
            else -> "MEDIUM"
        }
        title = title.replace(
            Regex("""[,.]?\s*\b(it'?s\s+)?(urgent|high priority|top priority|low priority|medium priority|not urgent|asap)\b[,.]?""", IC),
            "",
        )

        var contactId: String? = null
        ContactResolver.find(text, contacts)?.let { (contact, spoken) ->
            contactId = contact.id
            title = title.replace(Regex("""\s*\b(with|for|from|to|at)?\s*""" + Regex.escape(spoken) + "('s)?", IC), "")
        }

        var due: LocalDateTime? = null
        DatePhrases.find(title, now)?.let { m ->
            due = m.at
            title = title.removeRange(m.start, m.end).replace(Regex("""\s*\b(by|on|before|due)\s*$""", IC), "")
        }

        return OpportunityResult(
            title = capitalizedFirst(title.trim(' ', ',', '.', ';', ':', '-').replace(Regex("\\s{2,}"), " ")),
            priority = priority,
            tags = tags(text, knownTags),
            contactId = contactId,
            due = due,
        )
    }

    private val topicWords = listOf(
        """\btrain(ing|ings)?\b""" to "Training",
        """\bprojects?\b""" to "Project",
        """\b(proposal|quotation|quote)s?\b""" to "Proposal",
        """\bconsult(ing|ancy)?\b""" to "Consulting",
        """\bpartner(ship)?s?\b""" to "Partnership",
        """\bco-?pilot\b""" to "Copilot",
        """\b(ai|artificial intelligence)\b""" to "AI",
        """\bworkshops?\b""" to "Workshop",
        """\bcourses?\b""" to "Course",
        """\bfunding|grants?\b""" to "Funding",
    )

    /** Tags already in use that were said, then topics; at most four. */
    fun tags(text: String, knownTags: List<String>): List<String> {
        val found = mutableListOf<String>()
        for (tag in knownTags) {
            if (Regex("""\b""" + Regex.escape(tag) + """s?\b""", IC).containsMatchIn(text)) found += tag
        }
        for ((pattern, tag) in topicWords) {
            if (Regex(pattern, IC).containsMatchIn(text)) found += tag
        }
        return canonical(found, knownTags).take(4)
    }

    /** Use the spelling of a tag already in use; drop repeats. */
    fun canonical(tags: List<String>, knownTags: List<String>): List<String> {
        val seen = HashSet<String>()
        return tags.mapNotNull { tag ->
            val name = knownTags.firstOrNull { it.equals(tag, ignoreCase = true) } ?: capitalizedFirst(tag)
            if (seen.add(name.lowercase())) name else null
        }
    }

    // ─── Appointment ────────────────────────────────────────────────────────────

    fun appointment(text: String, contacts: List<Contact>, now: LocalDateTime = LocalDateTime.now()): AppointmentResult {
        val contactId = ContactResolver.find(text, contacts)?.first?.id
        val start = DatePhrases.find(text, now)?.at
        val lower = text.lowercase()
        val minutes = Regex("""for (\d+)\s*(minutes|mins|min)\b""").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""for (\d+(\.\d+)?)\s*hours?\b""").find(lower)?.groupValues?.get(1)?.toDoubleOrNull()?.let { (it * 60).toInt() }
            ?: when {
                lower.contains("an hour and a half") || lower.contains("hour and a half") -> 90
                lower.contains("half an hour") || lower.contains("30 minutes") -> 30
                Regex("""\bfor (an|one) hour\b""").containsMatchIn(lower) -> 60
                Regex("""\bfor two hours\b""").containsMatchIn(lower) -> 120
                else -> 60
            }
        val topic = Regex("""\b(about|to discuss|regarding|re|on the topic of)\b\s+""", IC).find(text)?.let { m ->
            capitalizedFirst(text.substring(m.range.last + 1).trim(' ', ',', '.'))
        }.orEmpty()
        return AppointmentResult(contactId, start, minutes.coerceIn(5, 600), topic)
    }

    private fun capitalizedFirst(s: String): String = s.replaceFirstChar { it.uppercase() }
}

/** Finds which saved contact a spoken name means. */
object ContactResolver {

    /**
     * The contact named in a sentence, and the words used for them. A full
     * name wins; a first or last name counts only when one contact has it.
     */
    fun find(text: String, contacts: List<Contact>): Pair<Contact, String>? {
        val named = contacts.filter { it.name.isNotBlank() }
        for (contact in named.sortedByDescending { it.name.length }) {
            val name = cleaned(contact.name)
            if (name.isNotEmpty() && containsWord(text, name)) return contact to name
        }
        val hits = LinkedHashMap<String, Pair<Contact, String>>()
        for (contact in named) {
            for (part in cleaned(contact.name).split(" ").filter { it.length >= 3 }) {
                if (containsWord(text, part)) hits[contact.id] = contact to part
            }
        }
        return hits.values.singleOrNull()
    }

    /** The contact a name means: exact, then a unique contact containing every spoken word. */
    fun match(name: String, contacts: List<Contact>): Contact? {
        val target = cleaned(name).lowercase()
        if (target.isEmpty()) return null
        contacts.firstOrNull { cleaned(it.name).lowercase() == target }?.let { return it }
        val words = target.split(" ").filter { it.isNotEmpty() }
        val partial = contacts.filter { c ->
            val full = cleaned(c.name).lowercase().split(" ")
            words.all { it in full }
        }
        return partial.singleOrNull()
    }

    /** "Dr. Natalie Oh" → "Natalie Oh". */
    private fun cleaned(name: String): String =
        name.replace(Regex("""^(dr|mr|mrs|ms|prof|professor|ir)\.?\s+""", RegexOption.IGNORE_CASE), "").trim()

    private fun containsWord(text: String, word: String): Boolean =
        Regex("""\b""" + Regex.escape(word) + """\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
}

/**
 * Dates and times in a spoken sentence: "today", "tomorrow", "the day after
 * tomorrow", "Friday", "next Tuesday", "20 December", "December 20th",
 * "in 3 days", "next week", with "3pm", "3:30 pm", "15:00", "noon", "at 4",
 * "morning". A weekday that has already passed this week means the coming one.
 */
object DatePhrases {

    /** What was found, and where ([start] inclusive, [end] exclusive) in the text. */
    data class Match(val at: LocalDateTime, val start: Int, val end: Int, val hasTime: Boolean)

    private val IC = setOf(RegexOption.IGNORE_CASE)

    private val weekdays = mapOf(
        "monday" to DayOfWeek.MONDAY, "tuesday" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "weds" to DayOfWeek.WEDNESDAY, "thursday" to DayOfWeek.THURSDAY,
        "thurs" to DayOfWeek.THURSDAY, "friday" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY,
    )
    private val months = mapOf(
        "january" to 1, "jan" to 1, "february" to 2, "feb" to 2, "march" to 3, "mar" to 3,
        "april" to 4, "apr" to 4, "may" to 5, "june" to 6, "jun" to 6, "july" to 7, "jul" to 7,
        "august" to 8, "aug" to 8, "september" to 9, "sept" to 9, "sep" to 9, "october" to 10, "oct" to 10,
        "november" to 11, "nov" to 11, "december" to 12, "dec" to 12,
    )
    private val numberWords = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
    )

    private val weekdayAlt = weekdays.keys.sortedByDescending { it.length }.joinToString("|")
    private val monthAlt = months.keys.sortedByDescending { it.length }.joinToString("|")

    private val dayAfterTomorrowRx = Regex("""\b(the\s+)?day after tomorrow\b""", IC)
    private val tomorrowRx = Regex("""\btomorrow\b""", IC)
    private val todayRx = Regex("""\b(today|tonight|this (morning|afternoon|evening))\b""", IC)
    private val weekday = Regex("""\b(?:(next|this|coming|this coming)\s+)?($weekdayAlt)\b""", IC)
    private val dayMonth = Regex("""\b(\d{1,2})(?:st|nd|rd|th)?\s+(?:of\s+)?($monthAlt)\b(?:,?\s*(\d{4})\b)?""", IC)
    private val monthDay = Regex("""\b($monthAlt)\s+(\d{1,2})(?:st|nd|rd|th)?\b(?:,?\s*(\d{4})\b)?""", IC)
    private val inPeriod = Regex("""\bin\s+(\d+|a|an|one|two|three|four|five|six|seven|eight|nine|ten)\s+(days?|weeks?|months?)\b""", IC)
    private val nextPeriod = Regex("""\bnext\s+(week|month)\b""", IC)

    private val amPm = Regex("""(?:\b(?:at|@)\s*)?\b(\d{1,2})(?::([0-5]\d))?\s*(a\.?m\.?|p\.?m\.?)(?![a-z])""", IC)
    private val clock = Regex("""(?:\b(?:at|@)\s*)?\b([01]?\d|2[0-3]):([0-5]\d)\b""", IC)
    private val noon = Regex("""(?:\b(?:at|@)\s*)?\b(noon|midday|midnight)\b""", IC)
    private val bareHour = Regex("""\b(?:at|@)\s*(\d{1,2})\b(?!\s*(?:minutes?|mins?|hours?|days?|weeks?|%|:|st|nd|rd|th))""", IC)
    private val partOfDay = Regex("""\b(?:in the\s+)?(morning|afternoon|evening)\b""", IC)

    private data class DatePart(
        val date: LocalDate,
        val start: Int,
        val end: Int,
        val bareWeekday: Boolean = false,
        /** "tonight", "this afternoon": the time when none is said. */
        val defaultTime: LocalTime? = null,
    )
    private data class TimePart(val time: LocalTime, val start: Int, val end: Int, val vague: Boolean)

    fun find(text: String, now: LocalDateTime = LocalDateTime.now()): Match? {
        val date = findDate(text, now.toLocalDate())
        val time = findTime(text, exclude = date)
        if (date == null && time == null) return null

        var at: LocalDateTime
        var start: Int
        var end: Int
        if (date != null) {
            val t = time?.time ?: date.defaultTime ?: LocalTime.of(9, 0)
            at = date.date.atTime(t)
            start = date.start
            end = date.end
            if (time != null) {
                // "next Tuesday at 3pm" is one phrase; a time said elsewhere isn't.
                val firstEnd = if (time.start < date.start) time.end else date.end
                val secondStart = maxOf(time.start, date.start)
                val gap = if (firstEnd <= secondStart) text.substring(firstEnd, secondStart) else ""
                if (Regex("""^[\s,]*(at|on|by|in the)?[\s,]*$""", IC).matches(gap)) {
                    start = minOf(time.start, date.start)
                    end = maxOf(time.end, date.end)
                }
            }
            // "Tuesday at 3pm" said on Tuesday at 4pm: the coming Tuesday.
            if (date.bareWeekday && at.isBefore(now)) at = at.plusDays(7)
        } else {
            time!!
            at = now.toLocalDate().atTime(time.time)
            if (at.isBefore(now)) at = at.plusDays(1)
            start = time.start
            end = time.end
        }
        // A weekday that has already passed this week means the coming one (iOS rule).
        val startOfToday = now.toLocalDate().atStartOfDay()
        if (at.isBefore(startOfToday) && at.isAfter(startOfToday.minusDays(7))) at = at.plusDays(7)
        return Match(at, start, end, time != null && !time.vague)
    }

    private fun findDate(text: String, today: LocalDate): DatePart? {
        val candidates = mutableListOf<DatePart>()
        dayAfterTomorrowRx.find(text)?.let { candidates += DatePart(today.plusDays(2), it.range.first, it.range.last + 1) }
        tomorrowRx.findAll(text).forEach { m ->
            if (candidates.none { m.range.first >= it.start && m.range.last < it.end }) {
                candidates += DatePart(today.plusDays(1), m.range.first, m.range.last + 1)
            }
        }
        todayRx.find(text)?.let {
            val v = it.value.lowercase()
            val default = when {
                v == "tonight" || v.endsWith("evening") -> LocalTime.of(19, 0)
                v.endsWith("afternoon") -> LocalTime.of(14, 0)
                else -> null
            }
            candidates += DatePart(today, it.range.first, it.range.last + 1, defaultTime = default)
        }
        weekday.find(text)?.let { m ->
            val modifier = m.groupValues[1].lowercase()
            val target = weekdays.getValue(m.groupValues[2].lowercase())
            var days = (target.value - today.dayOfWeek.value + 7) % 7
            if (modifier == "next" && days == 0) days = 7
            candidates += DatePart(today.plusDays(days.toLong()), m.range.first, m.range.last + 1, bareWeekday = modifier != "next")
        }
        dayMonth.find(text)?.let { m ->
            calendarDate(m.groupValues[1].toInt(), months.getValue(m.groupValues[2].lowercase()), m.groupValues[3], today)
                ?.let { candidates += DatePart(it, m.range.first, m.range.last + 1) }
        }
        monthDay.find(text)?.let { m ->
            calendarDate(m.groupValues[2].toInt(), months.getValue(m.groupValues[1].lowercase()), m.groupValues[3], today)
                ?.let { candidates += DatePart(it, m.range.first, m.range.last + 1) }
        }
        inPeriod.find(text)?.let { m ->
            val n = (m.groupValues[1].toIntOrNull() ?: numberWords[m.groupValues[1].lowercase()] ?: 1).toLong()
            val unit = m.groupValues[2].lowercase()
            val d = when {
                unit.startsWith("day") -> today.plusDays(n)
                unit.startsWith("week") -> today.plusWeeks(n)
                else -> today.plusMonths(n)
            }
            candidates += DatePart(d, m.range.first, m.range.last + 1)
        }
        nextPeriod.find(text)?.let { m ->
            val d = if (m.groupValues[1].equals("week", true)) today.plusWeeks(1) else today.plusMonths(1)
            // "next week" loses to "next Tuesday" at the same place; weekday regex won't match "next week".
            candidates += DatePart(d, m.range.first, m.range.last + 1)
        }
        // The earliest phrase; at the same place, the longest.
        return candidates.minWithOrNull(compareBy<DatePart> { it.start }.thenByDescending { it.end - it.start })
    }

    private fun calendarDate(day: Int, month: Int, year: String, today: LocalDate): LocalDate? {
        val y = year.toIntOrNull()
        val d = runCatching { LocalDate.of(y ?: today.year, Month.of(month), day) }.getOrNull() ?: return null
        // "20 March" said in December means next March.
        return if (y == null && d.isBefore(today)) d.plusYears(1) else d
    }

    private fun findTime(text: String, exclude: DatePart?): TimePart? {
        fun outside(r: IntRange) = exclude == null || r.last < exclude.start || r.first >= exclude.end
        val candidates = mutableListOf<TimePart>()
        amPm.findAll(text).firstOrNull { outside(it.range) }?.let { m ->
            var h = m.groupValues[1].toInt()
            val min = m.groupValues[2].toIntOrNull() ?: 0
            val pm = m.groupValues[3].lowercase().startsWith("p")
            if (h in 1..12) {
                if (pm && h != 12) h += 12
                if (!pm && h == 12) h = 0
                candidates += TimePart(LocalTime.of(h, min), m.range.first, m.range.last + 1, false)
            }
        }
        clock.findAll(text).firstOrNull { m -> outside(m.range) && candidates.none { m.range.first in it.start until it.end } }?.let { m ->
            var h = m.groupValues[1].toInt()
            // "at 3:30" with no am/pm is the afternoon; "07:30" keeps its zero.
            if (m.groupValues[1].length == 1 && h in 1..7) h += 12
            candidates += TimePart(LocalTime.of(h, m.groupValues[2].toInt()), m.range.first, m.range.last + 1, false)
        }
        noon.findAll(text).firstOrNull { outside(it.range) }?.let { m ->
            val t = if (m.groupValues[1].equals("midnight", true)) LocalTime.MIDNIGHT else LocalTime.NOON
            candidates += TimePart(t, m.range.first, m.range.last + 1, false)
        }
        if (candidates.isEmpty()) {
            bareHour.findAll(text).firstOrNull { outside(it.range) }?.let { m ->
                val h = m.groupValues[1].toInt()
                val hour = when (h) {
                    in 1..7 -> h + 12
                    in 8..23 -> h
                    else -> null
                }
                if (hour != null) candidates += TimePart(LocalTime.of(hour, 0), m.range.first, m.range.last + 1, false)
            }
        }
        if (candidates.isEmpty()) {
            partOfDay.findAll(text).firstOrNull { outside(it.range) }?.let { m ->
                val t = when (m.groupValues[1].lowercase()) {
                    "morning" -> LocalTime.of(9, 0)
                    "afternoon" -> LocalTime.of(14, 0)
                    else -> LocalTime.of(18, 0)
                }
                candidates += TimePart(t, m.range.first, m.range.last + 1, true)
            }
        }
        return candidates.minByOrNull { it.start }
    }
}
