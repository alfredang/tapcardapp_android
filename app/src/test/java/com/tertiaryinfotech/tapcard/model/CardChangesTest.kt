package com.tertiaryinfotech.tapcard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A card save sends only the fields that changed (a field cleared is sent as ""). */
class CardChangesTest {

    @Test fun onlyChangedFieldsAreSent() {
        val original = DigitalCard(id = "1", name = "Ann", title = "CEO", profilePhoto = "https://x/p.jpg")
        assertTrue(CardChanges.changes(original, original).isEmpty())
        val edited = original.copy(title = "", company = "ABC")
        assertEquals(mapOf("jobTitle" to "", "company" to "ABC"), CardChanges.changes(original, edited))
    }
}
