package com.tertiaryinfotech.tapcard.util

import android.net.Uri
import com.tertiaryinfotech.tapcard.model.DigitalCard
import com.tertiaryinfotech.tapcard.net.ApiConfig

/**
 * Phone + link helpers shared by the QR code, the WhatsApp action and the vCard.
 *
 * wa.me needs a digits-only *international* number — "96983731" alone makes
 * WhatsApp reply "the phone number shared via url is invalid". People type
 * local numbers on their cards, so every link goes through [internationalDigits]
 * with the account's default country code (Settings → Country code, synced with
 * the web). Keep in sync with the web's `lib/whatsapp.ts`.
 */
object PhoneNumber {

    const val DEFAULT_COUNTRY_CODE = "65"

    /** Dialling codes offered in Settings — same list as the web's `lib/countries.ts`. */
    val countries: List<Triple<String, String, String>> = listOf(
        Triple("65", "Singapore", "🇸🇬"), Triple("60", "Malaysia", "🇲🇾"),
        Triple("62", "Indonesia", "🇮🇩"), Triple("66", "Thailand", "🇹🇭"),
        Triple("63", "Philippines", "🇵🇭"), Triple("84", "Vietnam", "🇻🇳"),
        Triple("852", "Hong Kong", "🇭🇰"), Triple("86", "China", "🇨🇳"),
        Triple("886", "Taiwan", "🇹🇼"), Triple("81", "Japan", "🇯🇵"),
        Triple("82", "South Korea", "🇰🇷"), Triple("91", "India", "🇮🇳"),
        Triple("971", "United Arab Emirates", "🇦🇪"), Triple("61", "Australia", "🇦🇺"),
        Triple("44", "United Kingdom", "🇬🇧"), Triple("1", "United States / Canada", "🇺🇸"),
    )

    fun countryLabel(code: String): String =
        countries.firstOrNull { it.first == code }?.let { "${it.third} ${it.second} (+${it.first})" } ?: "+$code"

    /** National significant-number lengths for the dialling codes people pick most. */
    private val nationalLengths: Map<String, IntRange> = mapOf(
        "1" to 10..10, "44" to 9..10, "60" to 8..10, "61" to 9..9, "62" to 8..12,
        "63" to 10..10, "65" to 8..8, "66" to 8..9, "81" to 9..10, "82" to 8..10,
        "84" to 9..10, "86" to 11..11, "91" to 10..10, "852" to 8..8, "853" to 8..8,
        "886" to 9..9, "971" to 8..9,
    )

    /**
     * Digits-only international form: "9698 3731" → "6596983731",
     * "+60 12-345 6789" → "60123456789", "012-345 6789" with cc 60 → "60123456789".
     */
    fun internationalDigits(raw: String, countryCode: String = DEFAULT_COUNTRY_CODE): String {
        val trimmed = raw.trim()
        val digits = trimmed.filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        if (trimmed.startsWith("+")) return digits
        if (digits.startsWith("00")) return digits.drop(2)
        val cc = countryCode.filter(Char::isDigit).ifEmpty { DEFAULT_COUNTRY_CODE }
        if (digits.startsWith("0")) return cc + digits.trimStart('0')
        val range = nationalLengths[cc] ?: 7..12
        if (digits.startsWith(cc) && (digits.length - cc.length) in range && digits.length !in range) {
            return digits
        }
        return cc + digits
    }

    /**
     * True when the number is a fixed line, which can't be on WhatsApp:
     * Singapore numbers starting with 6, Malaysian numbers not starting with 1.
     * (Same rule as iOS `PhoneNumber.isLikelyLandline`.)
     */
    fun isLikelyLandline(raw: String, countryCode: String = DEFAULT_COUNTRY_CODE): Boolean {
        val digits = internationalDigits(raw, countryCode)
        if (digits.startsWith("65") && digits.length == 10) return digits[2] == '6'
        if (digits.startsWith("60") && digits.length in 10..11) return digits[2] != '1'
        return false
    }

    /** "+6596983731" — for tel: links and vCards, so a contact saved abroad still dials. */
    fun international(raw: String, countryCode: String = DEFAULT_COUNTRY_CODE): String =
        internationalDigits(raw, countryCode).let { if (it.isEmpty()) "" else "+$it" }
}

/** What a card's QR code opens. Server values match `User.qrMode` on the web. */
enum class QrMode(val serverValue: String, val label: String) {
    WHATSAPP("WHATSAPP", "WhatsApp"),
    LINKEDIN("LINKEDIN", "LinkedIn"),
    CARD("CARD", "Card"),

    /** Offline vCard — works without a published card or internet. App-only. */
    CONTACT("CONTACT", "Contact");

    companion object {
        fun fromServer(value: String?): QrMode =
            entries.firstOrNull { it.serverValue == value && it != CONTACT } ?: WHATSAPP

        /** Modes the account-wide default can be set to (synced with the web). */
        val defaults = listOf(WHATSAPP, LINKEDIN, CARD)
    }
}

object CardLinks {

    /** The number a card is reached on: WhatsApp field, else mobile, else office line. */
    fun whatsappNumber(card: DigitalCard, countryCode: String): String? =
        listOf(card.whatsapp, card.phone, card.officePhone)
            .firstOrNull { it.count(Char::isDigit) >= 6 }
            ?.let { PhoneNumber.internationalDigits(it, countryCode) }
            ?.takeIf { it.isNotEmpty() }

    /** Direct wa.me chat with the card's owner (used by the in-app WhatsApp button). */
    fun whatsappChat(card: DigitalCard, countryCode: String): String? =
        whatsappNumber(card, countryCode)?.let { "https://wa.me/$it" }

    /**
     * The card's LinkedIn profile as a clean https URL, or null. Accepts a bare
     * handle, `in/handle`, `linkedin.com/in/…` or a full URL, and rejects anything
     * that isn't a linkedin.com profile so a QR can't be pointed elsewhere.
     */
    fun linkedInUrl(card: DigitalCard): String? {
        val raw = card.linkedin.trim()
        if (raw.isEmpty()) return null
        val lower = raw.lowercase()
        val normalized = when {
            lower.startsWith("http://") || lower.startsWith("https://") -> raw
            lower.startsWith("linkedin.com/") || lower.startsWith("www.linkedin.com/") -> "https://$raw"
            else -> {
                val handle = raw.removePrefix("in/").trim('/')
                if (handle.isEmpty() || handle.any { it == '/' || it == '?' || it.isWhitespace() }) return null
                "https://www.linkedin.com/in/$handle"
            }
        }
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        if (host != "linkedin.com" && !host.endsWith(".linkedin.com")) return null
        val path = uri.path.orEmpty()
        if (!path.startsWith("/in/") || path.length <= 4 || uri.userInfo != null) return null
        return "https://www.linkedin.com$path"
    }

    fun publicUrl(card: DigitalCard): String? =
        card.slug.takeIf { it.isNotBlank() }?.let { "${ApiConfig.PUBLIC_WEB_URL}/c/$it" }

    private val honorifics = setOf("dr", "mr", "mrs", "ms", "mdm", "miss", "prof", "er", "ir")

    /**
     * "https://wa.me/6596983731?text=Hi%20Alfred%2C%20I%20have%20added%20your%20contact%20to%20my%20WhatsApp."
     * — what the WhatsApp QR encodes when no WhatsApp contact link is on file.
     * It has to be wa.me itself: WhatsApp's own scanner rejects any other URL as
     * "not a valid WhatsApp QR code", and a redirect through the card page left
     * iPhone Camera users stranded in the browser. Same text as the web's
     * `whatsappChatQr` and the iOS app.
     */
    fun whatsappChatQr(digits: String, name: String): String {
        val first = name.trim().split(Regex("\\s+"))
            .firstOrNull { it.isNotBlank() && it.lowercase().trim('.') !in honorifics }
            .orEmpty()
        val intro = if (first.isEmpty()) "Hi, I have added your contact to my WhatsApp."
        else "Hi $first, I have added your contact to my WhatsApp."
        return "https://wa.me/$digits?text=${percentEncode(intro)}"
    }

    /** RFC 3986 percent-encoding (spaces as %20, not "+", which WhatsApp would show literally). */
    private fun percentEncode(text: String): String = buildString {
        for (b in text.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in "-._~") append(c)
            else append("%%%02X".format(b.toInt() and 0xFF))
        }
    }

    private val contactLinkPattern =
        Regex("(?:wa\\.me|api\\.whatsapp\\.com)/qr/([A-Za-z0-9]+)", RegexOption.IGNORE_CASE)

    /**
     * Pulls your WhatsApp contact link out of pasted text or a scanned QR — the
     * share text WhatsApp gives wraps it in a sentence — as
     * "https://wa.me/qr/<code>". Null when there is none. Same rule as the
     * backend's `whatsappQrLink`.
     */
    fun whatsappContactLink(text: String): String? =
        contactLinkPattern.find(text)?.let { "https://wa.me/qr/${it.groupValues[1]}" }

    /**
     * Modes offered for this card. WhatsApp and LinkedIn are always offered: when
     * the card lacks the number or profile they need, the panel asks for it
     * inline instead of quietly showing some other code. The card link needs a
     * published card; the offline vCard always works.
     */
    fun availableModes(card: DigitalCard): List<QrMode> = buildList {
        add(QrMode.WHATSAPP)
        add(QrMode.LINKEDIN)
        if (publicUrl(card) != null) add(QrMode.CARD)
        add(QrMode.CONTACT)
    }

    /** The preferred mode if the card offers it, otherwise the first one that has a code to show. */
    fun resolveMode(card: DigitalCard, preferred: QrMode, countryCode: String, whatsappQr: String = ""): QrMode {
        val modes = availableModes(card)
        if (preferred in modes) return preferred
        return modes.firstOrNull { qrUrl(card, it, countryCode, whatsappQr) != null } ?: QrMode.CONTACT
    }

    /** True when the WhatsApp QR is your own WhatsApp contact code (adds you) rather than a chat link. */
    fun addsWhatsAppContact(mode: QrMode, whatsappQr: String): Boolean =
        mode == QrMode.WHATSAPP && whatsappQr.isNotBlank()

    /**
     * What the QR encodes, or null when the card lacks what the mode needs (no
     * number for WhatsApp, no LinkedIn profile, not published for the card link).
     *
     *  - WhatsApp: your WhatsApp contact link when one is on file (Settings →
     *    WhatsApp QR), else a wa.me chat link with a short intro.
     *  - LinkedIn: the profile URL itself.
     *  - Card: the public card page.
     *  - Contact: the offline vCard.
     */
    fun qrUrl(card: DigitalCard, mode: QrMode, countryCode: String, whatsappQr: String = ""): String? =
        when (mode) {
            QrMode.WHATSAPP -> whatsappQr.takeIf { it.isNotBlank() }
                ?: whatsappNumber(card, countryCode)?.let { whatsappChatQr(it, card.name) }
            QrMode.LINKEDIN -> linkedInUrl(card)
            QrMode.CARD -> publicUrl(card)?.let { "$it?src=qr" }
            QrMode.CONTACT -> VCard.build(card, countryCode)
        }

    /** [qrUrl], falling back to the offline vCard so there is always something to encode. */
    fun qrPayload(card: DigitalCard, mode: QrMode, countryCode: String, whatsappQr: String = ""): String =
        qrUrl(card, mode, countryCode, whatsappQr) ?: VCard.build(card, countryCode)

    fun caption(mode: QrMode, whatsappQr: String = ""): String = when (mode) {
        QrMode.WHATSAPP -> if (whatsappQr.isNotBlank()) "Scan to add me on WhatsApp" else "Scan to chat on WhatsApp"
        QrMode.LINKEDIN -> "Scan to connect on LinkedIn"
        QrMode.CARD -> "Scan to open my card"
        QrMode.CONTACT -> "Scan to save my contact"
    }

    /** One-line explanation under the caption. */
    fun detail(card: DigitalCard, mode: QrMode, countryCode: String, whatsappQr: String = ""): String = when (mode) {
        QrMode.WHATSAPP ->
            if (whatsappQr.isNotBlank()) "Saves you as a WhatsApp contact — the same code as in WhatsApp."
            else "Opens a WhatsApp chat with ${whatsappNumber(card, countryCode)?.let { "+$it" } ?: "you"}, with an intro message ready to send."
        QrMode.LINKEDIN -> "Opens your LinkedIn profile so they can connect in one tap."
        QrMode.CARD -> "Opens your digital card — they can save your contact from there."
        QrMode.CONTACT -> "Works offline — saves your details straight to their phone."
    }
}
