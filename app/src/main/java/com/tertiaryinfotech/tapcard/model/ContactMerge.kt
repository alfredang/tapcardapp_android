package com.tertiaryinfotech.tapcard.model

import com.tertiaryinfotech.tapcard.util.PhoneNumber
import java.text.DateFormat
import java.text.Normalizer
import java.util.Date

// ─────────────────────────────────────────────────────────────────────────────
// Re-scanning a card you already have no longer makes a duplicate.
//
// A scanned (or QR-captured) person is matched against your saved contacts
// and your leads inbox — by email, then phone/WhatsApp, then full name. A
// match opens that record with the card's new details filled in: anything
// the card adds or changes (a new email, phone, title, company…) wins, and
// the values it replaced are kept in the notes so nothing is lost.
// (Port of the iOS app's ContactMerge.swift.)
// ─────────────────────────────────────────────────────────────────────────────

/** Who a freshly captured person already is in your CRM. */
sealed interface ContactMatch {
    val displayName: String

    data class SavedContact(val contact: Contact) : ContactMatch {
        override val displayName: String get() = contact.displayName
    }

    data class SavedLead(val lead: Lead) : ContactMatch {
        override val displayName: String get() = lead.displayName
    }
}

/** What the edit form shows when a capture matched an existing record. */
data class ContactMerge(
    val match: ContactMatch,
    /** Labels of the fields the capture added or changed, e.g. ["Email", "Company"]. */
    val changes: List<String>,
    /** The capture on its own, for "Save as a new contact instead". */
    val asNew: Contact,
) {
    val isLead: Boolean get() = match is ContactMatch.SavedLead
}

/** The form's starting point for a capture: a matched record updated with it, or the capture alone. */
data class ContactDraft(val contact: Contact, val merge: ContactMerge?)

object ContactMatcher {

    /**
     * The record this capture most likely is, or null for someone new. A saved
     * contact always wins over a lead (otherwise the save would add a second
     * contact); within each, email beats phone beats name.
     */
    fun bestMatch(captured: Contact, contacts: List<Contact>, leads: List<Lead>, countryCode: String): ContactMatch? {
        fun <T> best(items: List<T>, asContact: (T) -> Contact): T? {
            var topScore = 0
            var top: T? = null
            for (item in items) {
                val s = score(captured, asContact(item), countryCode)
                if (s > 0 && s > topScore) {
                    topScore = s
                    top = item
                }
            }
            return top
        }
        best(contacts) { it }?.let { return ContactMatch.SavedContact(it) }
        best(leads) { it.toContact() }?.let { return ContactMatch.SavedLead(it) }
        return null
    }

    /** 3 = same email, 2 = same phone, 1 = same full name (two words or more). */
    fun score(a: Contact, b: Contact, countryCode: String): Int {
        val emailA = normalizedEmail(a.email)
        val emailB = normalizedEmail(b.email)
        if (emailA.isNotEmpty() && emailA == emailB) return 3

        val phonesA = listOf(a.phone, a.whatsapp).map { phoneKey(it, countryCode) }.filter { it.isNotEmpty() }
        val phonesB = listOf(b.phone, b.whatsapp).map { phoneKey(it, countryCode) }.filter { it.isNotEmpty() }
        if (phonesA.any { pa -> phonesB.any { samePhone(pa, it) } }) return 2

        val nameA = nameKey(a.name)
        if (nameA.size >= 2 && nameA == nameKey(b.name)) return 1
        return 0
    }

    // ─── Normalisation ──────────────────────────────────────────────────────

    fun normalizedEmail(s: String): String = s.trim().lowercase()

    fun phoneKey(s: String, countryCode: String): String = PhoneNumber.internationalDigits(s, countryCode)

    /** Same number, allowing for one side missing the country code. */
    fun samePhone(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.length < 8 || b.length < 8) return false
        return a.takeLast(8) == b.takeLast(8)
    }

    private val titles = setOf("dr", "mr", "mrs", "ms", "mdm", "miss", "prof", "sir", "er")
    private val nonLetters = Regex("[^\\p{L}]+")
    private val marks = Regex("\\p{Mn}+")

    /**
     * "HA Nhat Minh", "Nhat Minh Ha" and "Dr. Hà Nhật Minh" all give the same
     * key: lower-cased, accents folded, titles dropped, word order ignored.
     */
    fun nameKey(s: String): Set<String> {
        val folded = Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(marks, "")
            .lowercase()
            .replace("đ", "d")
        return folded.split(nonLetters).filter { it.isNotEmpty() && it !in titles }.toSet()
    }

    /** The form's starting point for a capture: the matched record updated with it, or the capture as new. */
    fun draft(
        captured: Contact,
        contacts: List<Contact>,
        leads: List<Lead>,
        countryCode: String,
        day: String = today(),
    ): ContactDraft {
        val match = bestMatch(captured, contacts, leads, countryCode) ?: return ContactDraft(captured, null)
        val base = when (match) {
            is ContactMatch.SavedContact -> match.contact
            is ContactMatch.SavedLead -> match.lead.toContact()
        }
        val (merged, changes) = base.merged(captured, countryCode, day)
        return ContactDraft(merged, ContactMerge(match, changes, captured))
    }

    /** Today, as the history line shows it ("4 Dec 2026"). */
    fun today(): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date())
}

private enum class FieldKind { NAME, TEXT, EMAIL, PHONE, URL }

private class MergeField(
    val label: String,
    val kind: FieldKind,
    val get: (Contact) -> String,
    val set: (Contact, String) -> Contact,
)

private val mergeFields = listOf(
    MergeField("Name", FieldKind.NAME, { it.name }) { c, v -> c.copy(name = v) },
    MergeField("Position", FieldKind.TEXT, { it.position }) { c, v -> c.copy(position = v) },
    MergeField("Company", FieldKind.TEXT, { it.company }) { c, v -> c.copy(company = v) },
    MergeField("Email", FieldKind.EMAIL, { it.email }) { c, v -> c.copy(email = v) },
    MergeField("Phone", FieldKind.PHONE, { it.phone }) { c, v -> c.copy(phone = v) },
    MergeField("WhatsApp", FieldKind.PHONE, { it.whatsapp }) { c, v -> c.copy(whatsapp = v) },
    MergeField("Address", FieldKind.TEXT, { it.address }) { c, v -> c.copy(address = v) },
    // Kept as labelled lines in the notes (see ContactNotes).
    MergeField("Office", FieldKind.PHONE, { it.officePhone }) { c, v -> c.withDetails(c.details.copy(office = v)) },
    MergeField("Website", FieldKind.URL, { it.website }) { c, v -> c.withDetails(c.details.copy(website = v)) },
    MergeField("LinkedIn", FieldKind.URL, { it.linkedin }) { c, v -> c.withDetails(c.details.copy(linkedin = v)) },
)

private fun sameValue(a: String, b: String, kind: FieldKind, countryCode: String): Boolean = when (kind) {
    FieldKind.NAME -> ContactMatcher.nameKey(a) == ContactMatcher.nameKey(b)
    FieldKind.EMAIL -> ContactMatcher.normalizedEmail(a) == ContactMatcher.normalizedEmail(b)
    FieldKind.PHONE -> ContactMatcher.samePhone(
        ContactMatcher.phoneKey(a, countryCode),
        ContactMatcher.phoneKey(b, countryCode),
    )
    FieldKind.URL -> {
        fun key(s: String): String {
            var u = s.trim().lowercase()
            for (prefix in listOf("https://", "http://", "www.")) if (u.startsWith(prefix)) u = u.removePrefix(prefix)
            return u.trimEnd('/')
        }
        key(a) == key(b)
    }
    FieldKind.TEXT -> {
        fun squash(s: String) = s.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
        squash(a) == squash(b)
    }
}

/**
 * True when [new] is no number to replace [old] with: fewer than 7 digits, or
 * only the end of the old number ("21300" of "6422 1300").
 */
internal fun isPhoneFragment(new: String, old: String): Boolean {
    val n = new.filter(Char::isDigit)
    val o = old.filter(Char::isDigit)
    return n.length < 7 || (n.length < o.length && o.endsWith(n))
}

/**
 * The open contact form updated from a photo or screenshot of the same
 * person ("Update from a photo or screenshot"): the same merge as a re-scan,
 * except this contact keeps its name, and the picture's leftover text isn't
 * added to the notes. Returns the updated contact and the changed fields' labels.
 */
fun Contact.updatedFromPicture(
    captured: Contact,
    countryCode: String,
    day: String = ContactMatcher.today(),
): Pair<Contact, List<String>> {
    val read = ContactNotes.parse(captured.notes)
    val incoming = captured.copy(
        name = if (name.isNotBlank()) "" else captured.name,
        notes = read.copy(opportunities = "", history = emptyList()).composed,
    )
    return merged(incoming, countryCode, day)
}

/**
 * This record updated with a new capture of the same person. Fields the
 * capture adds or changes take the new value; replaced values are kept in the
 * notes, dated ([day]). Tags and the record's id are kept. Returns the merged
 * contact and the labels of the fields that changed.
 */
fun Contact.merged(
    captured: Contact,
    countryCode: String,
    day: String = ContactMatcher.today(),
): Pair<Contact, List<String>> {
    var result = this
    val changes = mutableListOf<String>()
    val previous = mutableListOf<String>()

    for (field in mergeFields) {
        val new = field.get(captured).trim()
        val old = field.get(this).trim()
        if (new.isEmpty()) continue
        if (sameValue(old, new, field.kind, countryCode)) {
            // Same number, but the card spells it out in full ("+84 …").
            if (field.kind == FieldKind.PHONE && new.startsWith("+") && !old.startsWith("+")) {
                result = field.set(result, new)
            }
            continue
        }
        // A misread fragment ("21300" for "6422 1300") never replaces a number.
        if (field.kind == FieldKind.PHONE && old.isNotEmpty() && isPhoneFragment(new, old)) continue
        if (old.isNotEmpty()) previous += "${field.label}: $old"
        result = field.set(result, new)
        changes += field.label
    }

    // Opportunities: keep ours, add any lines the capture brings (a lead's
    // message), then a dated line with what was replaced.
    var notes = ContactNotes.parse(result.notes)
    val have = notes.opportunities.split("\n").map { it.trim().lowercase() }.toSet()
    val added = captured.opportunities.split("\n").map { it.trim() }
        .filter { it.isNotEmpty() && it.lowercase() !in have }
    if (added.isNotEmpty()) {
        notes = notes.copy(
            opportunities = (listOf(notes.opportunities) + added).filter { it.isNotEmpty() }.joinToString("\n"),
        )
        changes += "Opportunities"
    }
    if (previous.isNotEmpty()) {
        notes = notes.copy(
            history = notes.history + ("${ContactNotes.HISTORY_PREFIX} $day: " + previous.joinToString(" · ")),
        )
    }
    return result.copy(notes = notes.composed) to changes
}
