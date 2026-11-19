package com.tertiaryinfotech.tapcard.util

import com.tertiaryinfotech.tapcard.model.DigitalCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardLinksTest {

    @Test
    fun whatsappQrIsADirectWaMeLinkWithTheIntro() {
        assertEquals(
            "https://wa.me/6596983731?text=Hi%20Alfred%2C%20I%20have%20added%20your%20contact%20to%20my%20WhatsApp.",
            CardLinks.whatsappChatQr("6596983731", "Dr. Alfred Ang"),
        )
    }

    @Test
    fun introDropsTheNameWhenThereIsNone() {
        assertEquals(
            "https://wa.me/6596983731?text=Hi%2C%20I%20have%20added%20your%20contact%20to%20my%20WhatsApp.",
            CardLinks.whatsappChatQr("6596983731", "  "),
        )
    }

    @Test
    fun contactLinkIsPulledOutOfWhatsAppsShareText() {
        assertEquals(
            "https://wa.me/qr/ABC123XYZ",
            CardLinks.whatsappContactLink("Message me on WhatsApp. https://wa.me/qr/ABC123XYZ"),
        )
        assertEquals("https://wa.me/qr/Q1w2", CardLinks.whatsappContactLink("HTTPS://API.WHATSAPP.COM/qr/Q1w2?x=1"))
        assertNull(CardLinks.whatsappContactLink("https://wa.me/6596983731"))
    }

    @Test
    fun whatsappQrPrefersYourOwnContactCode() {
        val card = DigitalCard(name = "Alfred Ang", phone = "9698 3731")
        assertEquals(
            "https://wa.me/qr/ABC",
            CardLinks.qrUrl(card, QrMode.WHATSAPP, "65", whatsappQr = "https://wa.me/qr/ABC"),
        )
        assertEquals(
            "https://wa.me/6596983731?text=Hi%20Alfred%2C%20I%20have%20added%20your%20contact%20to%20my%20WhatsApp.",
            CardLinks.qrUrl(card, QrMode.WHATSAPP, "65"),
        )
    }

    @Test
    fun whatsappQrIsMissingWithoutANumber() {
        assertNull(CardLinks.qrUrl(DigitalCard(name = "Alfred Ang"), QrMode.WHATSAPP, "65"))
    }

    @Test
    fun scannedCardBecomesAContactWithExtrasInNotes() {
        val contact = DigitalCard(
            name = " Terence Tan ", title = "Director", company = "CPLC",
            phone = "9786 9732", officePhone = "6123 4567", website = "https://example.sg",
        ).toContact()
        assertEquals("Terence Tan", contact.name)
        assertEquals("9786 9732", contact.phone)
        assertEquals("Office: 6123 4567\nWebsite: https://example.sg", contact.notes)
    }
}
