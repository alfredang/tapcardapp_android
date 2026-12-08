package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.ContactNotes

/**
 * Reads the sender's contact details from a screenshot of an email
 * signature, on-device: ML Kit OCR (done by the caller), then [CardParser]
 * in signature mode, so the message around the signature is dropped. There's
 * no paper card, so the contact's card photo is drawn from the details
 * ([ContactBanner]). Port of iOS `SignatureReader`.
 */
object SignatureReader {

    /**
     * The contact in the OCR lines of a screenshot. [ownEmails] are yours
     * (account, your cards): the To/Cc of an email, never the contact's.
     */
    fun contact(
        rawLines: List<String>,
        countryCode: String = PhoneNumber.DEFAULT_COUNTRY_CODE,
        ownEmails: Set<String> = emptySet(),
    ): Contact {
        val own = ownEmails.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        // An email header in view ("from: Natalie Oh <natalie_oh@…>"): the sender's
        // address is the contact's email, and their name when no signature shows.
        val sender = CardParser.emailSender(rawLines, own)
        val lines = CardParser.signatureLines(rawLines)
        val card = CardParser.parseLines(lines, signature = true)
        var contact = card.toContact()
        if (contact.email.trim().lowercase() in own) contact = contact.copy(email = "")
        if (sender != null) {
            contact = contact.copy(
                email = sender.email,
                name = contact.name.takeIf { it.isNotBlank() } ?: sender.name,
            )
        }
        var notes = ContactNotes.parse(contact.notes)
        // "Main: 6422 1200 | DID: 6422 1300": the direct line is the person's
        // phone, the organisation's main line goes in Office.
        val digits = { s: String -> s.filter(Char::isDigit) }
        if (notes.office.isBlank()) {
            val taken = setOf(digits(contact.phone), digits(card.officePhone)).filter { it.isNotEmpty() }.toSet()
            CardParser.phones(lines)
                .firstOrNull { it.kind == CardParser.PhoneKind.OFFICE && digits(it.number) !in taken }
                ?.let { main ->
                    notes = notes.copy(office = main.number)
                    contact = contact.copy(notes = notes.composed)
                }
        }
        // WhatsApp is the mobile, never the office or direct line (a landline).
        val mobile = card.phone.trim()
        val whatsapp = mobile.takeIf { it.count(Char::isDigit) >= 6 && !PhoneNumber.isLikelyLandline(it, countryCode) }
        return dropUnseenPhones(contact.copy(whatsapp = whatsapp.orEmpty()), rawLines)
    }

    /**
     * Clears a mobile, office or WhatsApp number that can't be right: fewer
     * than 7 digits, or digits that aren't in the picture's text (all its
     * digits run together), so a fragment like "21300" never stands in for
     * "6422 1300".
     */
    fun dropUnseenPhones(contact: Contact, rawLines: List<String>): Contact {
        val seen = rawLines.joinToString("").filter(Char::isDigit)
        fun keep(number: String): String {
            val digits = number.filter(Char::isDigit)
            return if (digits.length >= 7 && seen.contains(digits)) number else ""
        }
        val notes = ContactNotes.parse(contact.notes)
        val office = notes.office.takeIf { it.isBlank() } ?: keep(notes.office)
        return contact.copy(
            phone = contact.phone.takeIf { it.isBlank() } ?: keep(contact.phone),
            whatsapp = contact.whatsapp.takeIf { it.isBlank() } ?: keep(contact.whatsapp),
            notes = if (office == notes.office) contact.notes else notes.copy(office = office).composed,
        )
    }
}
