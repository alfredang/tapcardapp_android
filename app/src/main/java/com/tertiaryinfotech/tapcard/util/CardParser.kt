package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.DigitalCard

/**
 * Turns the raw lines of text recognised on a business card into a structured
 * [DigitalCard]. The same role as the iOS app's on-device parser: regexes pick
 * out the unambiguous fields (email, phone, website), then simple heuristics
 * assign the remaining lines to name / title / company.
 */
object CardParser {

    // "._%+-" before the @: underscores too ("Natalie_Oh@kwsh.org.sg").
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    // Several labels allowed, so "abc.com.sg" is read whole.
    private val urlRegex = Regex("""(https?://)?(www\.)?[A-Za-z0-9\-]+(\.[A-Za-z0-9\-]+)*\.[A-Za-z]{2,}(/\S*)?""")
    // 7+ digits allowing spaces, dashes, dots, parens and a leading +.
    private val phoneRegex = Regex("""\+?\(?\d[\d\s().\-]{6,}\d""")

    private val titleKeywords = listOf(
        "manager", "director", "engineer", "developer", "ceo", "cto", "cfo", "coo",
        "founder", "president", "officer", "consultant", "analyst", "designer",
        "head", "lead", "executive", "specialist", "coordinator", "architect",
        "administrator", "supervisor", "partner", "associate", "owner", "sales",
        "marketing", "account", "vp", "vice president",
    )
    private val companyKeywords = listOf(
        "ltd", "limited", "llc", "inc", "incorporated", "corp", "corporation",
        "pte", "co.", "company", "group", "technologies", "technology", "solutions",
        "services", "systems", "consulting", "enterprise", "holdings", "industries",
        "academy", "studio", "labs", "global", "international", "infotech", "institute", "agency",
    )

    fun parse(rawText: String, signature: Boolean = false): DigitalCard =
        parseLines(rawText.lines(), signature)

    /**
     * @param signature the lines come from an email signature (see
     *   [signatureLines]), not a printed card: a job title wins over a company
     *   word on the same line, and text with no digits left over is a slogan,
     *   never part of the address.
     */
    fun parseLines(rawLines: List<String>, signature: Boolean = false): DigitalCard {
        val lines = rawLines
            .map { it.trim() }
            .filter { it.isNotBlank() }

        var email = ""
        var website = ""
        var linkedin = ""
        val found = mutableListOf<FoundPhone>()
        val leftovers = mutableListOf<String>()

        for (line in lines) {
            val emailMatch = emailRegex.find(line)
            if (email.isBlank() && emailMatch != null) {
                email = emailMatch.value
                continue
            }
            if (linkedin.isBlank() && line.lowercase().contains("linkedin.com/")) {
                linkedin = urlRegex.findAll(line).map { it.value }.firstOrNull { it.lowercase().contains("linkedin.com") } ?: line
                continue
            }
            // A website needs http, www. or a real domain ending, so a degree
            // or abbreviation ("Grad.Dip", "B.Sc", "Pte.Ltd") isn't one.
            val websiteMatch = if (website.isBlank() && !line.contains("@")) {
                urlRegex.findAll(line).map { it.value }.firstOrNull(::isLikelyWebsite)
            } else {
                null
            }
            if (websiteMatch != null) {
                website = websiteMatch
                continue
            }
            val phones = if (line.contains("@")) emptyList() else phones(line)
            if (phones.isNotEmpty()) {
                found += phones
                continue
            }
            leftovers.add(line)
        }
        val (mobile, office) = assign(found)

        // Heuristics over the remaining lines.
        var name = ""
        var title = ""
        var company = ""
        val addressParts = mutableListOf<String>()

        // A detected PERSON beats line-order heuristics: "Tertiary Infotech"
        // looks like a name to the capitalization check, while
        // "Dr. Alfred Ang, DACE, ACTA" fails it for being too long.
        val honorific = Regex("""\b(?:Dr|Prof|Professor|Mr|Mrs|Ms|Ir|Ar)\.?\s+[A-Z][A-Za-z'-]+(?:\s+[A-Z][A-Za-z'-]+){1,3}""")
        for (line in leftovers) {
            honorific.find(line)?.let { m ->
                if (name.isBlank()) name = m.value
            }
        }

        for (rawLine in leftovers) {
            var line = rawLine
            if (name.isNotBlank() && line.contains(name)) {
                // Strip the person out; classify whatever remains.
                line = line.replace(name, "").trim(' ', ',', '|')
                if (line.isBlank()) continue
            }
            val lower = line.lowercase()
            val hasTitleWord = titleKeywords.any { lower.contains(it) }
            val hasCompanyWord = companyKeywords.any { lower.contains(it) }
            when {
                // "Senior Executive, Community Training Institute" is a job title
                // in a signature, even though it names an institute.
                title.isBlank() && hasTitleWord && (signature || !hasCompanyWord) -> title = line
                company.isBlank() && hasCompanyWord -> company = line
                name.isBlank() && looksLikeName(line) -> name = line
                company.isBlank() && name.isNotBlank() && looksLikeName(line) -> company = line
                // A signature's slogan ("Always Professional, Always Caring").
                signature && line.none(Char::isDigit) -> Unit
                else -> addressParts.add(line)
            }
        }

        // If nothing matched a name yet, take the first leftover line.
        if (name.isBlank()) {
            leftovers.firstOrNull { it != title && it != company }?.let {
                name = it
                addressParts.remove(it)
            }
        }

        val address = addressParts
            .filter { it != name && it != title && it != company }
            .joinToString(", ")
            .take(180)

        return DigitalCard(
            name = name,
            title = title,
            company = company,
            phone = mobile,
            officePhone = office,
            email = email,
            website = website,
            linkedin = linkedin,
            address = address,
        )
    }

    // ─── Phones ─────────────────────────────────────────────────────────────────

    /** What a number's label says it is. */
    enum class PhoneKind { MOBILE, DIRECT, OFFICE, FAX, UNLABELLED }

    data class FoundPhone(val kind: PhoneKind, val number: String)

    private val mobileLabels = setOf("m", "mob", "mobile", "cell", "cellphone", "hp", "handphone", "h")
    private val directLabels = setOf("did", "direct", "dl", "dir", "ddi")
    private val officeLabels = setOf(
        "t", "tel", "telephone", "o", "office", "main", "p", "ph",
        "phone", "general", "hotline", "line", "gen", "w", "work",
    )
    private val faxLabels = setOf("f", "fax")

    /**
     * Every number in a line with its own label: "Main: 6422 1200 | DID:
     * 6422 1300" is a main line and a direct line, not one mobile. The label
     * is the word nearest before the number; an unlabelled Singapore number
     * is a mobile when it starts with 8 or 9 and a landline when it starts
     * with 6. (Port of iOS `ContactParser.phones(in:)`.)
     */
    fun phones(line: String): List<FoundPhone> {
        var cursor = 0
        val out = mutableListOf<FoundPhone>()
        for (m in phoneRegex.findAll(line)) {
            val label = line.substring(cursor, m.range.first)
            cursor = m.range.last + 1
            val number = m.value.trim()
            if (number.count(Char::isDigit) !in 7..15) continue
            out += FoundPhone(kind(label, number), number)
        }
        return out
    }

    /** Every number in the lines, in order. */
    fun phones(lines: List<String>): List<FoundPhone> = lines.flatMap { phones(it) }

    private fun kind(label: String, number: String): PhoneKind {
        val words = label.lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        for (word in words.asReversed()) {
            if (word in faxLabels) return PhoneKind.FAX
            if (word in mobileLabels) return PhoneKind.MOBILE
            if (word in directLabels) return PhoneKind.DIRECT
            if (word in officeLabels) return PhoneKind.OFFICE
        }
        var digits = number.filter(Char::isDigit)
        if (digits.length == 10 && digits.startsWith("65")) digits = digits.drop(2)
        if (digits.length == 8) {
            when (digits[0]) {
                '8', '9' -> return PhoneKind.MOBILE
                '6' -> return PhoneKind.OFFICE
            }
        }
        return PhoneKind.UNLABELLED
    }

    /**
     * (mobile, office): the first mobile; a direct line beats the main line for
     * the office number; unlabelled numbers fill the office line, then the
     * mobile. Fax numbers are dropped.
     */
    private fun assign(phones: List<FoundPhone>): Pair<String, String> {
        fun first(kind: PhoneKind) = phones.firstOrNull { it.kind == kind }?.number
        var mobile = first(PhoneKind.MOBILE).orEmpty()
        var office = (first(PhoneKind.DIRECT) ?: first(PhoneKind.OFFICE)).orEmpty()
        for (p in phones.filter { it.kind == PhoneKind.UNLABELLED }) {
            if (office.isEmpty()) office = p.number
            else if (mobile.isEmpty()) mobile = p.number
        }
        return mobile to office
    }

    // ─── Email signatures ───────────────────────────────────────────────────────

    private val headerLine = Regex("""^(from|to|cc|bcc|subject|sent|date|reply-to|mailed-by|signed-by|security)\s*:""")
    private val toMe = Regex("""^to me\b""")
    private val sentTime = Regex("""\b\d{1,2}:\d{2}\s?(am|pm)\b""")
    private val headerAddress = Regex("""^[^<>@]{0,80}<[^<>\s]+@[^<>\s]+>$""")
    private val headerLabel = Regex("""^[a-z-]+\s*:""")
    private val headerLabels = setOf(
        "from", "to", "cc", "bcc", "date", "sent", "subject", "replyto", "mailedby", "signedby", "security",
    )
    private val greeting = Regex("""^(dear|hi|hello|hey|good (morning|afternoon|evening))\b""")
    private val signOff = Regex(
        """^(thanks|thank you|many thanks|regards|best|best regards|kind regards|warm regards|warmest regards|sincerely|yours sincerely|yours faithfully|yours truly|cheers|rgds|br)\b""",
    )
    private val disclaimerWords = listOf("confidential", "intended recipient", "disclaimer", "privileged", "unsubscribe")
    private val socialWords = setOf(
        "facebook", "instagram", "linkedin", "twitter", "x", "youtube",
        "tiktok", "whatsapp", "telegram", "follow", "us", "on", "find",
    )

    /**
     * The lines of a screenshot that belong to the sender's signature. Drops
     * the message around it (greetings, sentences, sign-offs), the To/Cc
     * header lines (your own address), disclaimers and social-network
     * labels, and repeats inside a line ("Senior Executive, Community
     * Training Institute | Community Training Institute"). An email header in
     * view (From/To/Cc, "to me, …", "Name <address>", the sent time) is
     * dropped too: the sender is read from it by [emailSender].
     *
     * A line said twice (the sender's name in the header and in the
     * signature) is kept once, where it last appears: in the signature.
     */
    fun signatureLines(lines: List<String>): List<String> {
        val seen = mutableSetOf<String>()
        return keptLines(lines).asReversed().filter { seen.add(it.lowercase()) }.reversed()
    }

    private fun keptLines(lines: List<String>): List<String> = lines.mapNotNull { raw ->
        val line = dedupeSegments(raw.trim())
        val lower = line.lowercase()
        val words = line.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val hasDigits = line.any(Char::isDigit)
        when {
            line.isEmpty() -> null
            headerLine.containsMatchIn(lower) -> null
            toMe.containsMatchIn(lower) -> null
            isHeaderAddress(line) -> null
            !lower.contains("@") && sentTime.containsMatchIn(lower) -> null
            greeting.containsMatchIn(lower) -> null
            words.size <= 4 && signOff.containsMatchIn(lower) -> null
            disclaimerWords.any { lower.contains(it) } -> null
            // Message text: a long line, or a sentence, with no number in it.
            !hasDigits && !lower.contains("@") &&
                (words.size >= 9 || (words.size >= 5 && listOf(".", "?", "!").any { line.endsWith(it) })) -> null
            // "Facebook | Instagram", "LinkedIn · X".
            else -> {
                val tokens = lower.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
                if (tokens.isNotEmpty() && !hasDigits && !line.contains(".") && tokens.all { it in socialWords }) null else line
            }
        }
    }

    // ─── Email headers ──────────────────────────────────────────────────────────

    /** The sender of an email whose header is on screen. */
    data class EmailSender(val name: String, val email: String)

    /**
     * The sender in an email header on screen: "from: Natalie Oh
     * <natalie_oh@kwsh.org.sg>" (Gmail's details, Outlook's "From:"), a
     * "from:" label with the address on a following line (OCR that reads the
     * label column first), or else the first "Name <address>" line. To/Cc
     * lines, "to me, …" and [own] (your addresses) never count. Addresses are
     * lower-cased. Port of iOS `ContactParser.emailSender`.
     */
    fun emailSender(lines: List<String>, own: Set<String> = emptySet()): EmailSender? {
        val mine = own.map { it.trim().lowercase() }.toSet()
        var fromNext = false
        var fallback: EmailSender? = null
        for (raw in lines) {
            val line = raw.trim()
            val lower = line.lowercase()
            val label = headerLabel.find(lower)?.value?.filter(Char::isLetter)
            val email = emailRegex.find(line)?.value?.lowercase()
            val candidate = email?.takeIf { it !in mine }?.let { EmailSender(senderName(line), it) }
            if (toMe.containsMatchIn(lower)) {
                fromNext = false
                continue
            }
            if (label != null && label in headerLabels) {
                if (label == "from") {
                    if (candidate != null) return candidate
                    fromNext = email == null
                } else {
                    fromNext = false
                }
                continue
            }
            if (fromNext && candidate != null) return candidate
            fromNext = false
            if (fallback == null && candidate != null && isHeaderAddress(line)) fallback = candidate
        }
        return fallback
    }

    /** "Natalie Oh <natalie@…>", "\"Dr. Alfred Ang\" <angch@…>". */
    private fun isHeaderAddress(line: String): Boolean = headerAddress.matches(line)

    /** The display name before the address, without label, quotes or brackets. */
    private fun senderName(line: String): String {
        var text = line
        emailRegex.find(text)?.let { text = text.substring(0, it.range.first) }
        text = text.replaceFirst(Regex("""^[A-Za-z-]+\s*:"""), "")
        val name = text.trim { it in " \t<>\"'“”,;:()" }
        return if (name.contains("@")) "" else name
    }

    /** "A, B | B" → "A, B": drops a "|"-separated part already said by another. */
    private fun dedupeSegments(line: String): String {
        val parts = line.split("|").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) return line
        val kept = parts.filterIndexed { i, part ->
            parts.withIndex().none { (j, other) ->
                j != i && other.length >= part.length && other.contains(part, ignoreCase = true) &&
                    (other.length > part.length || j < i)
            }
        }
        return kept.joinToString(" | ")
    }

    /** A short line of mostly letters with 1–4 words reads like a person's name. */
    private fun looksLikeName(line: String): Boolean {
        if (line.any { it.isDigit() }) return false
        val words = line.split(" ").filter { it.isNotBlank() }
        if (words.size !in 1..4) return false
        val letters = line.count { it.isLetter() }
        return letters >= line.length * 0.6
    }

    /**
     * True for "www.x.y", "https://…" or a host ending in a known domain.
     * (Port of the iOS ContactParser.isLikelyWebsite.)
     */
    fun isLikelyWebsite(raw: String): Boolean {
        val s = raw.trim().lowercase()
        if (!s.contains(".") || s.contains("@") || s.contains(" ")) return false
        if (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("www.")) return true
        val host = s.split("/").firstOrNull() ?: s
        val tld = host.split(".").lastOrNull() ?: return false
        return tld in knownTlds
    }

    /**
     * Common domain endings. Anything else needs "http" or "www." to count as a
     * website, so "Grad.Dip", "B.Sc" or "Pte.Ltd" on a card don't.
     */
    private val knownTlds = setOf(
        "com", "net", "org", "edu", "gov", "mil", "int", "info", "biz", "io", "ai", "co",
        "app", "dev", "tech", "online", "site", "xyz", "me", "tv", "asia", "global", "group",
        "pro", "academy", "agency", "consulting", "solutions", "studio", "design", "cloud",
        "sg", "my", "vn", "id", "th", "ph", "hk", "tw", "cn", "jp", "kr", "in", "au", "nz",
        "uk", "us", "ca", "de", "fr", "nl", "ch", "ae", "sa", "qa", "gh", "ng", "ke", "za",
    )
}
