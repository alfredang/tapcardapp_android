package com.tertiaryinfotech.tapcard.model

/**
 * The structure inside a contact's `notes`.
 *
 * The backend Contact has no office-phone, website or LinkedIn columns, so
 * those travel as labelled lines in `notes` ("Office: …", "Website: …",
 * "LinkedIn: …"), which is how scanned cards have always saved them, and how
 * the web CRM shows them. The app reads them into their own fields (the
 * Company section) and writes them back in the same form. The rest of the
 * notes is the contact's opportunities (free text), followed by any
 * "Before the card scanned on …" lines a re-scan added.
 */
data class ContactNotes(
    val office: String = "",
    val website: String = "",
    val linkedin: String = "",
    /** Free text: follow-ups, opportunities. */
    val opportunities: String = "",
    /** "Before the card scanned on …: Email: … · Company: …", oldest first. */
    val history: List<String> = emptyList(),
) {
    /** Back to the `notes` string: labelled lines, opportunities, history. */
    val composed: String
        get() {
            val parts = mutableListOf<String>()
            if (office.trim().isNotEmpty()) parts += "$OFFICE ${office.trim()}"
            if (website.trim().isNotEmpty()) parts += "$WEBSITE ${website.trim()}"
            if (linkedin.trim().isNotEmpty()) parts += "$LINKEDIN ${linkedin.trim()}"
            val text = opportunities.trim()
            if (text.isNotEmpty()) parts += text
            parts += history
            return parts.joinToString("\n")
        }

    companion object {
        const val HISTORY_PREFIX = "Before the card scanned on"
        private const val OFFICE = "Office:"
        private const val WEBSITE = "Website:"
        private const val LINKEDIN = "LinkedIn:"

        fun parse(notes: String): ContactNotes {
            var office = ""
            var website = ""
            var linkedin = ""
            val history = mutableListOf<String>()
            val free = mutableListOf<String>()
            for (raw in notes.split("\n")) {
                val line = raw.trim()
                if (line.startsWith(HISTORY_PREFIX)) {
                    history += line
                    continue
                }
                val lower = line.lowercase()
                fun value(label: String): String? =
                    if (lower.startsWith(label.lowercase())) line.drop(label.length).trim().ifEmpty { null } else null
                when {
                    office.isEmpty() && value(OFFICE) != null -> office = value(OFFICE)!!
                    website.isEmpty() && value(WEBSITE) != null -> website = value(WEBSITE)!!
                    linkedin.isEmpty() && value(LINKEDIN) != null -> linkedin = value(LINKEDIN)!!
                    else -> free += raw
                }
            }
            return ContactNotes(office, website, linkedin, free.joinToString("\n").trim(), history)
        }
    }
}

/** The contact's notes, structured. */
val Contact.details: ContactNotes get() = ContactNotes.parse(notes)

/** Office line, from the notes. */
val Contact.officePhone: String get() = details.office
val Contact.website: String get() = details.website
val Contact.linkedin: String get() = details.linkedin

/** The notes' free text: follow-ups and opportunities. */
val Contact.opportunities: String get() = details.opportunities
val Contact.noteHistory: List<String> get() = details.history

fun Contact.withDetails(details: ContactNotes): Contact = copy(notes = details.composed)
