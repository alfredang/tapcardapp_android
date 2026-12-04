package com.tertiaryinfotech.tapcard.model

import com.tertiaryinfotech.tapcard.util.PhoneNumber
import com.tertiaryinfotech.tapcard.util.QrMode
import kotlinx.serialization.Serializable

/**
 * Account preferences edited in the app's Settings and on the web's /settings
 * page — both read and write the same User columns via `/api/mobile/settings`,
 * so a change on either shows up on the other.
 */
@Serializable
data class UserSettings(
    /** Default dialling code, digits only ("65"). Turns local numbers into working wa.me links. */
    val countryCode: String = PhoneNumber.DEFAULT_COUNTRY_CODE,
    /** What the card's QR opens by default: WHATSAPP | LINKEDIN | CARD. */
    val qrMode: String = QrMode.WHATSAPP.serverValue,
    /**
     * Your own WhatsApp contact link ("https://wa.me/qr/…"), copied from
     * WhatsApp → QR code; "" when unset. When set, the WhatsApp QR is the same
     * code WhatsApp shows: scanning adds you as a contact.
     */
    val whatsappQr: String = "",
    /**
     * The account's contact categories, in display order. Empty until changed;
     * the app then shows [ContactTags.defaults].
     */
    val contactTags: List<String> = emptyList(),
) {
    val defaultQrMode: QrMode get() = QrMode.fromServer(qrMode)
}
