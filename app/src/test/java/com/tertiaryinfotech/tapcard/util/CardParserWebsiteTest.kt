package com.tertiaryinfotech.tapcard.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Degrees and company suffixes with dots must not be read as a website. */
class CardParserWebsiteTest {

    @Test fun realWebsites() {
        assertTrue(CardParser.isLikelyWebsite("www.tertiaryinfotech.com"))
        assertTrue(CardParser.isLikelyWebsite("https://abc.io/team"))
        assertTrue(CardParser.isLikelyWebsite("abc.com.sg"))
        assertTrue(CardParser.isLikelyWebsite("Seatown.com"))
        assertTrue(CardParser.isLikelyWebsite("www.example.zzz"))
    }

    @Test fun notWebsites() {
        assertFalse(CardParser.isLikelyWebsite("Grad.Dip"))
        assertFalse(CardParser.isLikelyWebsite("B.Sc"))
        assertFalse(CardParser.isLikelyWebsite("Pte.Ltd"))
        assertFalse(CardParser.isLikelyWebsite("ann@abc.com"))
        assertFalse(CardParser.isLikelyWebsite("no dots"))
        assertFalse(CardParser.isLikelyWebsite("M.B.A"))
    }

    @Test fun parserSkipsDegreesAndFindsTheRealSite() {
        val card = CardParser.parse("Ann Tan\nGrad.Dip, B.Sc\nABC Pte.Ltd\nann@abc.com\nwww.abc.com.sg")
        assertTrue(card.website, card.website.contains("abc.com.sg"))
        assertFalse(card.website.contains("grad", ignoreCase = true))
    }
}
