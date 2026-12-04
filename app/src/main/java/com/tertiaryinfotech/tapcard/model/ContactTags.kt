package com.tertiaryinfotech.tapcard.model

/**
 * Categories for contacts.
 *
 * A contact's categories are its `tags` — a comma-separated string, the same
 * field the web CRM shows and edits ("vip, event, referral"), so they sync.
 * The list to choose from is the account's `contactTags` setting (synced with
 * the web and iOS); when it is empty the app offers [defaults]. It also picks
 * up any tag a contact already carries (one typed on the web, say).
 */
object ContactTags {
    val defaults = listOf("Work", "Personal", "Business", "Clients", "Investors")
    const val MAX_LENGTH = 30

    /** "work, VIP ,, Work" → ["work", "VIP"]: trimmed, blanks and repeats (ignoring case) dropped, order kept. */
    fun parse(raw: String): List<String> {
        val seen = HashSet<String>()
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && seen.add(it.lowercase()) }
    }

    fun join(tags: List<String>): String = tags.joinToString(", ")

    /**
     * A category name as typed: trimmed, inner spaces collapsed, no commas (the
     * separator), at most 30 characters. Empty when nothing is left.
     */
    fun clean(name: String): String =
        name.replace(",", " ")
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .take(MAX_LENGTH)

    fun same(a: String, b: String): Boolean = a.equals(b, ignoreCase = true)

    /** The account's list as shown: its own, or the defaults while it has none. */
    fun effective(accountTags: List<String>): List<String> = accountTags.ifEmpty { defaults }
}

/** The contact's categories, parsed from `tags`. */
val Contact.tagList: List<String> get() = ContactTags.parse(tags)

fun Contact.withTags(tags: List<String>): Contact = copy(tags = ContactTags.join(tags))

fun Contact.hasTag(tag: String): Boolean = tagList.any { ContactTags.same(it, tag) }
