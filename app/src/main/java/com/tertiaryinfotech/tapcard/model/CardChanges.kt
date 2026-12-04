package com.tertiaryinfotech.tapcard.model

/**
 * A card save sends only the fields that changed (iOS 1.6.9 fix). Every save
 * used to send the whole card from the copy on the device, so a copy missing
 * the profile photo or LinkedIn link (set on the web or another phone) erased
 * them on the server. An emptied field is sent as "", which clears it.
 */
object CardChanges {

    /** A card's fields as the server stores them (PATCH /api/mobile/cards/{id}). */
    fun wireFields(card: DigitalCard): Map<String, String> = mapOf(
        "fullName" to card.name.trim(),
        "jobTitle" to card.title.trim(),
        "company" to card.company.trim(),
        "department" to card.department.trim(),
        "tagline" to card.tagline.trim(),
        "bio" to card.bio.trim(),
        "about" to card.about.trim(),
        "mobile" to card.phone.trim(),
        "officePhone" to card.officePhone.trim(),
        "whatsapp" to card.whatsapp.trim(),
        "email" to card.email.trim(),
        "website" to normalizeUrl(card.website),
        "address" to card.address.trim(),
        "linkedin" to card.linkedin.trim(),
        "facebook" to card.facebook.trim(),
        "instagram" to card.instagram.trim(),
        "tiktok" to card.tiktok.trim(),
        "twitter" to card.twitter.trim(),
        "telegram" to card.telegram.trim(),
        "youtube" to card.youtube.trim(),
        "profilePhoto" to card.profilePhoto.trim(),
        "companyLogo" to card.companyLogo.trim(),
        "coverBanner" to card.coverBanner.trim(),
        "theme" to card.theme.ifBlank { "MODERN" },
        "accentColor" to accentHex(card.accentColor),
    )

    /** The fields [edited] changed from [original], as the server stores them. */
    fun changes(original: DigitalCard, edited: DigitalCard): Map<String, String> {
        val before = wireFields(original)
        return wireFields(edited).filter { (key, value) -> before[key] != value }
    }

    /** "" for "match the design", else "#RRGGBB". */
    fun accentHex(argb: Long): String = if (argb == ACCENT_AUTO) "" else "#%06X".format(argb and 0xFFFFFF)

    /** The backend validates website as a URL: prefix bare domains so an edit doesn't 400. */
    fun normalizeUrl(raw: String): String {
        val v = raw.trim()
        if (v.isEmpty()) return ""
        return if (v.startsWith("http://", true) || v.startsWith("https://", true)) v else "https://$v"
    }
}
