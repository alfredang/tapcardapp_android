package com.tertiaryinfotech.tapcard.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ContactNotesTest {

    @Test fun parsesLabelledLinesOpportunitiesAndHistory() {
        val notes = "Office: 6123 4567\nwebsite: www.abc.com\nLinkedIn: linkedin.com/in/ann\n" +
            "Follow up on training\nCall in Jan\nBefore the card scanned on 1 Dec 2026: Email: old@abc.com"
        val parsed = ContactNotes.parse(notes)
        assertEquals("6123 4567", parsed.office)
        assertEquals("www.abc.com", parsed.website)
        assertEquals("linkedin.com/in/ann", parsed.linkedin)
        assertEquals("Follow up on training\nCall in Jan", parsed.opportunities)
        assertEquals(listOf("Before the card scanned on 1 Dec 2026: Email: old@abc.com"), parsed.history)
    }

    @Test fun composeRoundTrips() {
        val details = ContactNotes(
            office = " 6123 4567 ", website = "abc.com", opportunities = "Send proposal",
            history = listOf("Before the card scanned on 1 Dec 2026: Phone: 999"),
        )
        assertEquals(
            "Office: 6123 4567\nWebsite: abc.com\nSend proposal\nBefore the card scanned on 1 Dec 2026: Phone: 999",
            details.composed,
        )
        assertEquals(details.copy(office = "6123 4567"), ContactNotes.parse(details.composed))
    }

    @Test fun plainNotesAreAllOpportunities() {
        val parsed = ContactNotes.parse("Met at the expo")
        assertEquals("Met at the expo", parsed.opportunities)
        assertEquals("", parsed.office)
        assertEquals("", ContactNotes.parse("").composed)
    }

    @Test fun contactAccessorsAndWithDetails() {
        val c = Contact(notes = "Office: 611\nHi").withDetails(ContactNotes.parse("Office: 611\nHi").copy(linkedin = "in/x"))
        assertEquals("611", c.officePhone)
        assertEquals("in/x", c.linkedin)
        assertEquals("Hi", c.opportunities)
    }
}
