package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.ContactMatcher
import com.tertiaryinfotech.tapcard.model.ContactNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A screenshot of an email signature (Kwong Wai Shiu Hospital), as OCR reads
 * it: the message above and the slogan below must not leak in. Mirrors the
 * iOS `SignatureReaderTests`.
 */
class SignatureReaderTest {
    private val ocr = listOf(
        "Thank you for your time and consideration. We look forward to receiving your proposal and quotation.",
        "Natalie Oh",
        "Senior Executive, Community Training Institute | Community Training Institute",
        "KWONG WAI SHIU HOSPITAL",
        "705 Serangoon Road Singapore 328127",
        "Main: 6422 1200 | DID: 6422 1300",
        "Visit us at: www.kwsh.org.sg | Facebook | Instagram",
        "Always Professional, Always Caring",
    )

    @Test fun signatureScreenshot() {
        val c = SignatureReader.contact(ocr)
        val notes = ContactNotes.parse(c.notes)
        assertEquals("Natalie Oh", c.name)
        assertEquals("Senior Executive, Community Training Institute", c.position)
        assertEquals("KWONG WAI SHIU HOSPITAL", c.company)
        assertEquals("705 Serangoon Road Singapore 328127", c.address)
        assertEquals("6422 1300", c.phone)          // the direct line
        assertEquals("6422 1200", notes.office)     // the main line
        assertEquals("www.kwsh.org.sg", notes.website)
        assertEquals("", c.whatsapp)                // a landline is never WhatsApp
        assertFalse(c.notes.contains("Always"))
        assertFalse(c.notes.contains("Thank you"))
        assertEquals("", notes.opportunities)
    }

    private val header = listOf(
        "RE: Request for Quotation - Training Management System (TPG & AIC LMS Integra",
        "Natalie Oh",
        "to me, tansc@tertiaryinfotech.com",
        "Dec 7, 2026, 8:24 AM",
        "from: Natalie Oh <Natalie_Oh@kwsh.org.sg>",
        "to: \"Dr. Alfred Ang\" <angch@tertiaryinfotech.com>",
        "cc: \"tansc@tertiaryinfotech.com\" <tansc@tertiaryinfotech.com>",
        "date: Dec 7, 2026, 8:24 AM",
        "Dear Dr Alfred,",
    )
    private val own = setOf("angch@tertiaryinfotech.com")

    /** Gmail's header details: the sender's address, never yours (To) or the Cc. */
    @Test fun emailHeaderGivesSenderAddress() {
        val c = SignatureReader.contact(header, ownEmails = own)
        assertEquals("natalie_oh@kwsh.org.sg", c.email)
        assertEquals("Natalie Oh", c.name)
        assertEquals("", c.phone)   // the date is not a number to call

        // Header and signature in one screenshot.
        val both = SignatureReader.contact(header + ocr, ownEmails = own)
        assertEquals("natalie_oh@kwsh.org.sg", both.email)
        assertEquals("Natalie Oh", both.name)
        assertEquals("KWONG WAI SHIU HOSPITAL", both.company)
        assertEquals("6422 1300", both.phone)
    }

    /** OCR that reads the label column first, then the values. */
    @Test fun emailHeaderColumns() {
        val lines = listOf(
            "from:", "to:", "cc:", "Natalie Oh <Natalie_Oh@kwsh.org.sg>",
            "\"Dr. Alfred Ang\" <angch@tertiaryinfotech.com>",
        )
        assertEquals(
            CardParser.EmailSender("Natalie Oh", "natalie_oh@kwsh.org.sg"),
            CardParser.emailSender(lines, own),
        )
        assertEquals(
            "natalie_oh@kwsh.org.sg",
            CardParser.emailSender(listOf("From:", "Natalie Oh <natalie_oh@kwsh.org.sg>"))?.email,
        )
    }

    /** Your own address in a signature (a reply quoting yours) is never the contact's. */
    @Test fun ownEmailIsCleared() {
        val c = SignatureReader.contact(listOf("Alfred Ang", "angch@tertiaryinfotech.com"), ownEmails = own)
        assertEquals("", c.email)
    }

    /** The captured header merges into the saved contact, filling the email. */
    @Test fun headerCaptureMergesIntoExistingContact() {
        val saved = Contact(id = "c1", name = "Natalie Oh", company = "KWONG WAI SHIU HOSPITAL", phone = "6422 1300")
        val captured = SignatureReader.contact(listOf("from: Natalie Oh <Natalie_Oh@kwsh.org.sg>"))
        val draft = ContactMatcher.draft(captured, listOf(saved), emptyList(), "65")
        assertEquals("c1", draft.contact.id)
        assertEquals("natalie_oh@kwsh.org.sg", draft.contact.email)
        assertEquals("KWONG WAI SHIU HOSPITAL", draft.contact.company)
        assertEquals("6422 1300", draft.contact.phone)
    }

    /** A number the picture doesn't show, or a fragment of one, is dropped. */
    @Test fun readerDropsAPhoneNotInTheText() {
        val lines = listOf("Natalie Oh", "DID: 6422 1300")
        val c = Contact(
            name = "Natalie Oh",
            phone = "9123 4567",       // not in the picture
            whatsapp = "21300",        // too short
            notes = ContactNotes(office = "6422 1300").composed,
        )
        val cleaned = SignatureReader.dropUnseenPhones(c, lines)
        assertEquals("", cleaned.phone)
        assertEquals("", cleaned.whatsapp)
        assertEquals("6422 1300", ContactNotes.parse(cleaned.notes).office)
        // The signature's own numbers stay.
        assertEquals("6422 1300", SignatureReader.contact(ocr).phone)
    }

    @Test fun signatureLinesDropTheMessageAndRepeats() {
        val lines = CardParser.signatureLines(
            listOf(
                "To: me@example.com",
                "Hi Alfred,",
                "Best regards,",
                "Senior Executive, Community Training Institute | Community Training Institute",
                "Facebook | Instagram",
                "This email is confidential and intended only for the recipient.",
            ),
        )
        assertEquals(listOf("Senior Executive, Community Training Institute"), lines)
    }

    @Test fun mobileInASignatureIsWhatsApp() {
        val c = SignatureReader.contact(listOf("Jane Tan", "Sales Manager", "Acme Pte Ltd", "M: 9123 4567 | T: 6123 4567"))
        assertEquals("9123 4567", c.phone)
        assertEquals("9123 4567", c.whatsapp)
        assertEquals("6123 4567", ContactNotes.parse(c.notes).office)
    }

    @Test fun labelledPhones() {
        val found = CardParser.phones("Tel: 6123 4567 | Mobile: 9123 4567 | Fax: 6123 4568")
        assertEquals(
            listOf(CardParser.PhoneKind.OFFICE, CardParser.PhoneKind.MOBILE, CardParser.PhoneKind.FAX),
            found.map { it.kind },
        )
        val card = CardParser.parseLines(listOf("Jane Tan", "Tel: 6123 4567 | Mobile: 9123 4567"))
        assertEquals("9123 4567", card.phone)
        assertEquals("6123 4567", card.officePhone)
    }

    @Test fun unlabelledSingaporeNumbers() {
        val card = CardParser.parseLines(listOf("Jane Tan", "6123 4567", "9123 4567"))
        assertEquals("9123 4567", card.phone)
        assertEquals("6123 4567", card.officePhone)
    }

    @Test fun landline() {
        assertTrue(PhoneNumber.isLikelyLandline("6422 1300"))
        assertFalse(PhoneNumber.isLikelyLandline("9123 4567"))
        assertTrue(PhoneNumber.isLikelyLandline("03-1234 5678", "60"))
        assertFalse(PhoneNumber.isLikelyLandline("012-345 6789", "60"))
    }
}

/** The screenshot banner's initials and colours (same as iOS `ContactBanner`). */
class BannerStyleTest {
    @Test fun initials() {
        assertEquals("KWSH", BannerStyle.initials("KWONG WAI SHIU HOSPITAL", "Natalie Oh"))
        assertEquals("TI", BannerStyle.initials("Tertiary Infotech Pte Ltd", ""))
        assertEquals("NO", BannerStyle.initials("", "Natalie Oh"))
        assertEquals("?", BannerStyle.initials("", ""))
    }

    @Test fun paletteIsStableAndMatchesIos() {
        // iOS: hash = fold(7) { (h * 31 + scalar) & 0x7fffffff } over the lowercased company, % 10.
        assertEquals(BannerStyle.gradients[3], BannerStyle.palette("Kwong Wai Shiu Hospital", "Natalie Oh"))
        assertEquals(BannerStyle.gradients[5], BannerStyle.palette("", "Tertiary Infotech"))
    }
}
