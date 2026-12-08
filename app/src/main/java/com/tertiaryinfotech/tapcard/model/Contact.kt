package com.tertiaryinfotech.tapcard.model

import com.tertiaryinfotech.tapcard.util.PhoneNumber
import kotlinx.serialization.Serializable

/**
 * A person you've saved — the Android twin of the web app's `Contact` model.
 * Populated by hand, by saving a captured [Lead], from a scanned QR code or a
 * scanned paper business card. Synced to the shared backend so it also appears
 * in the web CRM.
 *
 * Office line, website and LinkedIn live inside [notes] as labelled lines
 * (see [ContactNotes]); categories are the comma-separated [tags]
 * (see [ContactTags]).
 */
@Serializable
data class Contact(
    val id: String = "",
    val name: String = "",
    val company: String = "",
    val position: String = "",
    val email: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val address: String = "",
    val notes: String = "",
    val tags: String = "",
    /** When the scanned card photo last changed on the server (ISO), or "" for none. */
    val cardImageAt: String = "",
) {
    /** Best single-line label for list rows. */
    val displayName: String
        get() = name.ifBlank { company.ifBlank { email.ifBlank { "Unnamed contact" } } }

    /** Secondary line: "Position · Company" with whichever parts exist. */
    val subtitle: String
        get() = listOf(position, company).filter { it.isNotBlank() }.joinToString(" · ")

    /**
     * WhatsApp defaults to the mobile: no app can look a number up on WhatsApp,
     * and a mobile usually is on it (never the office line, never a landline:
     * a signature's direct line is often the only number).
     */
    fun withWhatsAppFromMobile(countryCode: String = PhoneNumber.DEFAULT_COUNTRY_CODE): Contact =
        if (whatsapp.isBlank() && phone.count(Char::isDigit) >= 6 && !PhoneNumber.isLikelyLandline(phone, countryCode)) {
            copy(whatsapp = phone.trim())
        } else {
            this
        }
}
