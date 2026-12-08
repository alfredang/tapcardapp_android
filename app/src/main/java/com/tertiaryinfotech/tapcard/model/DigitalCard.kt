package com.tertiaryinfotech.tapcard.model

import com.tertiaryinfotech.tapcard.util.PhoneNumber
import kotlinx.serialization.Serializable
import java.util.UUID

/** "Match the design" — the card uses its theme's accent. Sent to the server as "". */
const val ACCENT_AUTO: Long = 0L

/**
 * A digital business card. Fields mirror the web app's Card model so the two
 * stay in sync. Stored locally as JSON (see CardStore) and synced to the backend
 * when signed in.
 */
@Serializable
data class DigitalCard(
    val id: String = UUID.randomUUID().toString(),

    // Identity
    val name: String = "",        // -> fullName
    val title: String = "",       // -> jobTitle
    val company: String = "",
    val department: String = "",
    val tagline: String = "",
    val bio: String = "",
    val about: String = "",

    // Contact
    val phone: String = "",       // -> mobile
    val officePhone: String = "",
    val whatsapp: String = "",
    val email: String = "",
    val website: String = "",
    val address: String = "",

    // Social
    val linkedin: String = "",
    val facebook: String = "",
    val instagram: String = "",
    val tiktok: String = "",
    val twitter: String = "",
    val telegram: String = "",
    val youtube: String = "",

    // Media (URLs, matching the web app)
    val profilePhoto: String = "",
    val companyLogo: String = "",
    val coverBanner: String = "",

    // Design
    val theme: String = "CORPORATE",
    /** ARGB accent chosen on purpose, or [ACCENT_AUTO] to follow the theme (web: empty accentColor). */
    val accentColor: Long = ACCENT_AUTO,

    /** Public web-card slug once synced to the backend (empty for local-only cards). */
    val slug: String = "",
    val createdAtEpoch: Long = 0L,
) {
    /** True when there's nothing meaningful to show/share. */
    val isBlank: Boolean
        get() = listOf(name, title, company, phone, email, website, address).all { it.isBlank() }

    /** Best single-line label for list rows. */
    val displayName: String
        get() = name.ifBlank { company.ifBlank { email.ifBlank { "Untitled card" } } }

    /** Secondary line: "Title · Company" with whichever parts exist. */
    val subtitle: String
        get() = listOf(title, company).filter { it.isNotBlank() }.joinToString(" · ")

    /** All populated social links as (label, url) pairs. */
    val socialLinks: List<Pair<String, String>>
        get() = listOf(
            "LinkedIn" to linkedin,
            "Instagram" to instagram,
            "X" to twitter,
            "Facebook" to facebook,
            "TikTok" to tiktok,
            "Telegram" to telegram,
            "YouTube" to youtube,
        ).filter { it.second.isNotBlank() }

    /**
     * Converts a scanned person's card into a saveable [Contact]. Contacts have
     * no website, landline or LinkedIn field, so those go into the notes (same
     * layout as the iOS app: "Office: …", "Website: …", "LinkedIn: …"; see
     * [ContactNotes]).
     * No app can check whether a number is on WhatsApp; a card's mobile usually
     * is, so it fills an empty WhatsApp (never the office line).
     */
    fun toContact(): Contact {
        val mobileFirst = phone.trim().ifEmpty { officePhone.trim() }
        // A landline (a signature's direct line) is never WhatsApp.
        val whatsappNumber = whatsapp.trim().ifEmpty {
            phone.trim().takeUnless { PhoneNumber.isLikelyLandline(it) }.orEmpty()
        }
        val extras = buildList {
            if (phone.isNotBlank() && officePhone.isNotBlank()) add("Office: ${officePhone.trim()}")
            if (website.isNotBlank()) add("Website: ${website.trim()}")
            if (linkedin.isNotBlank()) add("LinkedIn: ${linkedin.trim()}")
        }.joinToString("\n")
        return Contact(
            name = name.trim(),
            company = company.trim(),
            position = title.trim(),
            email = email.trim(),
            phone = mobileFirst,
            whatsapp = whatsappNumber,
            address = address.trim(),
            notes = extras,
        )
    }

    /**
     * Your card's WhatsApp defaults to its mobile — the number the WhatsApp QR
     * already chats with — so the card and the QR agree. Null when there is
     * nothing to fill (WhatsApp already set, or no mobile).
     */
    fun withWhatsAppFromMobile(): DigitalCard? =
        if (whatsapp.isBlank() && phone.count(Char::isDigit) >= 6 && !PhoneNumber.isLikelyLandline(phone)) {
            copy(whatsapp = phone.trim())
        } else {
            null
        }

    /**
     * This card with the fields an edit changed ([edited] vs [original]) applied
     * on top — so a save made from an older copy keeps what another save, the
     * web or another device has set since.
     */
    fun applying(edited: DigitalCard, original: DigitalCard): DigitalCard {
        val before = CardChanges.wireFields(original)
        val after = CardChanges.wireFields(edited)
        fun <T> pick(field: String, mine: T, theirs: T): T = if (before[field] != after[field]) theirs else mine
        return copy(
            name = pick("fullName", name, edited.name),
            title = pick("jobTitle", title, edited.title),
            company = pick("company", company, edited.company),
            department = pick("department", department, edited.department),
            tagline = pick("tagline", tagline, edited.tagline),
            bio = pick("bio", bio, edited.bio),
            about = pick("about", about, edited.about),
            phone = pick("mobile", phone, edited.phone),
            officePhone = pick("officePhone", officePhone, edited.officePhone),
            whatsapp = pick("whatsapp", whatsapp, edited.whatsapp),
            email = pick("email", email, edited.email),
            website = pick("website", website, edited.website),
            address = pick("address", address, edited.address),
            linkedin = pick("linkedin", linkedin, edited.linkedin),
            facebook = pick("facebook", facebook, edited.facebook),
            instagram = pick("instagram", instagram, edited.instagram),
            tiktok = pick("tiktok", tiktok, edited.tiktok),
            twitter = pick("twitter", twitter, edited.twitter),
            telegram = pick("telegram", telegram, edited.telegram),
            youtube = pick("youtube", youtube, edited.youtube),
            profilePhoto = pick("profilePhoto", profilePhoto, edited.profilePhoto),
            companyLogo = pick("companyLogo", companyLogo, edited.companyLogo),
            coverBanner = pick("coverBanner", coverBanner, edited.coverBanner),
            theme = pick("theme", theme, edited.theme),
            accentColor = pick("accentColor", accentColor, edited.accentColor),
        )
    }
}
