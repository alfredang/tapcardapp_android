package com.tertiaryinfotech.tapcard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactTagsTest {

    @Test fun parseTrimsAndDropsBlanksAndRepeats() =
        assertEquals(listOf("work", "VIP"), ContactTags.parse("work, VIP ,, Work"))

    @Test fun joinUsesCommaSpaceLikeIos() =
        assertEquals("Work, Investors", ContactTags.join(listOf("Work", "Investors")))

    @Test fun cleanRemovesCommasCollapsesSpacesAndCaps() {
        assertEquals("Key clients", ContactTags.clean("  Key,  clients "))
        assertEquals(ContactTags.MAX_LENGTH, ContactTags.clean("x".repeat(50)).length)
        assertEquals("", ContactTags.clean(" , "))
    }

    @Test fun defaultsWhenTheAccountHasNone() {
        assertEquals(listOf("Work", "Personal", "Business", "Clients", "Investors"), ContactTags.effective(emptyList()))
        assertEquals(listOf("VIP"), ContactTags.effective(listOf("VIP")))
    }

    @Test fun contactTagHelpersIgnoreCase() {
        val c = Contact(tags = "Work,clients")
        assertEquals(listOf("Work", "clients"), c.tagList)
        assertTrue(c.hasTag("CLIENTS"))
        assertFalse(c.hasTag("Investors"))
        assertEquals("Work, clients, VIP", c.withTags(c.tagList + "VIP").tags)
    }
}
