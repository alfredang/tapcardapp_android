package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.DigitalCard

/**
 * Turns the raw lines of text recognised on a business card into a structured
 * [DigitalCard]. The same role as the iOS app's on-device parser: regexes pick
 * out the unambiguous fields (email, phone, website), then simple heuristics
 * assign the remaining lines to name / title / company.
 */
object CardParser {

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

    fun parse(rawText: String): DigitalCard {
        val lines = rawText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        var email = ""
        var phone = ""
        var website = ""
        val leftovers = mutableListOf<String>()

        for (line in lines) {
            val emailMatch = emailRegex.find(line)
            val phoneMatch = phoneRegex.find(line)
            val websiteMatch = if (website.isBlank() && !line.contains("@")) {
                urlRegex.findAll(line).map { it.value }.firstOrNull(::isLikelyWebsite)
            } else {
                null
            }
            when {
                email.isBlank() && emailMatch != null -> email = emailMatch.value
                // A website needs http, www. or a real domain ending, so a degree
                // or abbreviation ("Grad.Dip", "B.Sc", "Pte.Ltd") isn't one.
                websiteMatch != null -> website = websiteMatch
                phone.isBlank() && phoneMatch != null && !line.contains("@") &&
                    phoneMatch.value.count { it.isDigit() } in 7..15 -> phone = phoneMatch.value.trim()
                else -> leftovers.add(line)
            }
        }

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
            when {
                title.isBlank() && titleKeywords.any { lower.contains(it) } &&
                    !companyKeywords.any { lower.contains(it) } -> title = line
                company.isBlank() && companyKeywords.any { lower.contains(it) } -> company = line
                name.isBlank() && looksLikeName(line) -> name = line
                company.isBlank() && name.isNotBlank() && looksLikeName(line) -> company = line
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
            phone = phone,
            email = email,
            website = website,
            address = address,
        )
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
