package com.tertiaryinfotech.tapcard.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Re-scanning someone you already have updates them instead of adding a duplicate. */
class ContactMatcherTest {

    private val cc = "65"
    private val day = "4 Dec 2026"

    private val ann = Contact(id = "c1", name = "Ann Tan", email = "ann@abc.com", phone = "9123 4567", company = "ABC")
    private val bob = Contact(id = "c2", name = "Bob Lim", phone = "+65 8111 2222")

    @Test fun emailBeatsPhoneBeatsName() {
        val captured = Contact(name = "Ann Tan", email = "ANN@abc.com ", phone = "81112222")
        val match = ContactMatcher.bestMatch(captured, listOf(bob, ann), emptyList(), cc)
        assertEquals(ContactMatch.SavedContact(ann), match)
        assertEquals(3, ContactMatcher.score(captured, ann, cc))
        assertEquals(2, ContactMatcher.score(captured, bob, cc))
    }

    @Test fun phoneMatchesWithOrWithoutCountryCode() {
        val captured = Contact(name = "Someone", phone = "+65 9123-4567")
        assertEquals(2, ContactMatcher.score(captured, ann, cc))
        assertTrue(ContactMatcher.samePhone("6591234567", "91234567"))
        assertFalse(ContactMatcher.samePhone("1234567", "1234567 ".trim() + "8"))
    }

    @Test fun whatsappNumberCountsAsAPhone() {
        val captured = Contact(name = "B", whatsapp = "8111 2222")
        assertEquals(2, ContactMatcher.score(captured, bob, cc))
    }

    @Test fun fullNameNeedsTwoWordsAndIgnoresOrderAccentsAndTitles() {
        assertEquals(1, ContactMatcher.score(Contact(name = "Dr. Hà Nhật Minh"), Contact(name = "Nhat Minh HA"), cc))
        assertEquals(0, ContactMatcher.score(Contact(name = "Ann"), Contact(name = "Ann"), cc))
        assertEquals(setOf("minh", "nhat", "ha"), ContactMatcher.nameKey("Mr Hà Nhật Minh"))
    }

    @Test fun noMatchIsSomeoneNew() {
        val captured = Contact(name = "Carol Ng", email = "carol@x.com")
        assertNull(ContactMatcher.bestMatch(captured, listOf(ann, bob), emptyList(), cc))
        val draft = ContactMatcher.draft(captured, listOf(ann), emptyList(), cc, day)
        assertNull(draft.merge)
        assertEquals(captured, draft.contact)
    }

    @Test fun savedContactBeatsLead() {
        val lead = Lead(id = "l1", name = "Ann Tan", email = "ann@abc.com")
        val captured = Contact(name = "Ann Tan", email = "ann@abc.com")
        val match = ContactMatcher.bestMatch(captured, listOf(ann), listOf(lead), cc)
        assertTrue(match is ContactMatch.SavedContact)
        val leadOnly = ContactMatcher.bestMatch(captured, emptyList(), listOf(lead), cc)
        assertEquals(ContactMatch.SavedLead(lead), leadOnly)
    }

    @Test fun mergeTakesNewValuesAndKeepsReplacedOnesInHistory() {
        val captured = Contact(
            name = "Ann Tan", email = "ann@xyz.com", phone = "91234567", company = "XYZ Pte Ltd",
            notes = "Website: www.xyz.com",
        )
        val draft = ContactMatcher.draft(captured, listOf(ann.copy(tags = "Work")), emptyList(), cc, day)
        val merged = draft.contact
        assertEquals("c1", merged.id)
        assertEquals("Work", merged.tags)
        assertEquals("ann@xyz.com", merged.email)
        assertEquals("XYZ Pte Ltd", merged.company)
        assertEquals("9123 4567", merged.phone) // same number: unchanged
        assertEquals("www.xyz.com", merged.website)
        assertEquals(listOf("Company", "Email", "Website"), draft.merge!!.changes.sorted())
        assertEquals(
            listOf("Before the card scanned on 4 Dec 2026: Company: ABC · Email: ann@abc.com"),
            merged.noteHistory,
        )
        assertEquals(captured, draft.merge!!.asNew)
        assertFalse(draft.merge!!.isLead)
    }

    @Test fun samePhoneSpelledOutInFullIsUpgradedSilently() {
        val (merged, changes) = ann.merged(Contact(phone = "+65 9123 4567"), cc, day)
        assertEquals("+65 9123 4567", merged.phone)
        assertTrue(changes.isEmpty())
        assertTrue(merged.noteHistory.isEmpty())
    }

    @Test fun leadMessageIsAddedToOpportunities() {
        val lead = Lead(id = "l1", name = "Ann Tan", email = "ann@abc.com", message = "Interested in AI training")
        val (merged, changes) = ann.copy(notes = "Met at expo").merged(lead.toContact(), cc, day)
        assertEquals("Met at expo\nInterested in AI training", merged.opportunities)
        assertEquals(listOf("Opportunities"), changes)
    }

    // ─── Update from a photo or screenshot ──────────────────────────────────

    private val natalie = Contact(id = "c9", name = "Natalie Oh", company = "KWONG WAI SHIU HOSPITAL", phone = "6422 1300")

    @Test fun mergeKeepsTheNumberWhenTheCaptureHasAFragment() {
        val (merged, changes) = natalie.merged(Contact(name = "Natalie Oh", phone = "21300"), cc, day)
        assertEquals("6422 1300", merged.phone)
        assertFalse("Phone" in changes)
        // Nor a shorter end of it that still has 7 digits.
        assertEquals("+65 6422 1300", Contact(phone = "+65 6422 1300").merged(Contact(phone = "4221300"), cc, day).first.phone)
    }

    @Test fun pictureUpdateFillsTheEmailAndKeepsThePhoneAndName() {
        val captured = Contact(name = "Natalie O.", email = "natalie_oh@kwsh.org.sg", phone = "21300")
        val (updated, changes) = natalie.updatedFromPicture(captured, cc, day)
        assertEquals("c9", updated.id)
        assertEquals("natalie_oh@kwsh.org.sg", updated.email)
        assertEquals("6422 1300", updated.phone)
        assertEquals("Natalie Oh", updated.name)
        assertEquals("KWONG WAI SHIU HOSPITAL", updated.company)
        assertEquals(listOf("Email"), changes)
    }

    @Test fun pictureUpdateWithNothingNew() {
        val (_, changes) = natalie.updatedFromPicture(Contact(name = "Natalie Oh", phone = "6422 1300"), cc, day)
        assertTrue(changes.isEmpty())
    }
}
