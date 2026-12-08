package com.tertiaryinfotech.tapcard.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.tertiaryinfotech.tapcard.model.Contact
import com.tertiaryinfotech.tapcard.model.ContactNotes
import java.io.ByteArrayOutputStream

/**
 * A business-card picture drawn from a contact's details, for a contact
 * captured from a screenshot (an email signature has no paper card). The same
 * design as the iOS `ContactBanner`: a coloured band on the left with the
 * company's initials and name, the person on the right. Saved as the
 * contact's card photo, so it shows in Contacts, on the web and on iOS.
 */
object ContactBanner {

    /** 1050 × 600 pt at 1.5×, as on iOS. */
    const val WIDTH = 1575
    const val HEIGHT = 900

    private const val INK = 0xFF19112D.toInt()
    private const val MUTED = 0xFF655C7A.toInt()

    fun render(contact: Contact, details: ContactNotes = ContactNotes.parse(contact.notes)): Bitmap {
        val w = WIDTH.toFloat()
        val h = HEIGHT.toFloat()
        val u = w / 100f
        val (startHex, endHex) = BannerStyle.palette(contact.company, contact.name)
        val start = BannerStyle.argb(startHex)
        val end = BannerStyle.argb(endHex)

        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFFFFFFF.toInt())

        // ── Left band: gradient, initials badge, company ──
        val band = 30 * u
        c.drawRect(0f, 0f, band, h, Paint().apply { shader = LinearGradient(0f, 0f, band, h, start, end, Shader.TileMode.CLAMP) })
        val cx = band / 2
        val r = 17 * u / 2
        val companyPaint = text(2.5f * u, 0xF2FFFFFF.toInt(), Typeface.create("sans-serif-medium", Typeface.BOLD)).apply { textAlign = Paint.Align.CENTER }
        val companyLines = if (contact.company.isNotBlank()) wrap(contact.company.trim(), companyPaint, band - 5 * u, 3) else emptyList()
        val bandBlock = 17 * u + if (companyLines.isEmpty()) 0f else 2.4f * u + companyLines.size * 3.2f * u
        val cy = (h - bandBlock) / 2 + r
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x2EFFFFFF })
        c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.35f * u
            color = 0x8CFFFFFF.toInt()
        })
        val initials = BannerStyle.initials(contact.company, contact.name)
        val initialsPaint = text(if (initials.length > 2) 6 * u else 8 * u, 0xFFFFFFFF.toInt(), Typeface.create("sans-serif-black", Typeface.BOLD)).apply {
            textAlign = Paint.Align.CENTER
        }
        c.drawText(initials, cx, cy - (initialsPaint.descent() + initialsPaint.ascent()) / 2, initialsPaint)
        var bandY = cy + r + 2.4f * u - companyPaint.ascent()
        for (line in companyLines) {
            c.drawText(line, cx, bandY, companyPaint)
            bandY += 3.2f * u
        }

        // ── Right side: the person ──
        val left = band + 5 * u
        val maxW = w - left - 5 * u
        val name = text(5.6f * u, INK, Typeface.create("sans-serif", Typeface.BOLD))
        val position = text(2.7f * u, MUTED, Typeface.create("sans-serif-medium", Typeface.NORMAL))
        val company = text(2.7f * u, start, Typeface.create("sans-serif-medium", Typeface.BOLD))
        val row = text(2.5f * u, INK, Typeface.create("sans-serif", Typeface.NORMAL))

        val rows = buildList {
            if (contact.phone.isNotBlank()) add(Icon.PHONE to contact.phone.trim())
            val office = details.office.trim()
            if (office.isNotEmpty() && office.filter(Char::isDigit) != contact.phone.filter(Char::isDigit)) add(Icon.OFFICE to office)
            if (contact.email.isNotBlank()) add(Icon.EMAIL to contact.email.trim())
            val site = details.website.trim().replace(Regex("^https?://", RegexOption.IGNORE_CASE), "").trimEnd('/')
            if (site.isNotEmpty()) add(Icon.WEB to site)
            if (contact.address.isNotBlank()) add(Icon.PIN to contact.address.trim())
        }

        // Measure the block so it sits in the middle of the card.
        val nameLines = wrap(contact.name.trim().ifEmpty { contact.company.trim() }, name, maxW, 2)
        val positionLines = if (contact.position.isNotBlank()) wrap(contact.position.trim(), position, maxW, 2) else emptyList()
        val showCompany = contact.company.isNotBlank() && contact.name.isNotBlank()
        val rowLines = rows.map { (icon, value) -> icon to wrap(value, row, maxW - 4 * u, if (icon == Icon.PIN) 2 else 1) }
        val lineH = 3.6f * u
        var blockH = nameLines.size * 6.6f * u + positionLines.size * 3.6f * u + (if (showCompany) 3.6f * u else 0f) + 3.2f * u
        blockH += rowLines.sumOf { it.second.size.toDouble() }.toFloat() * lineH + rows.size * 1.3f * u
        var y = maxOf(4 * u, (h - blockH) / 2) - name.ascent()

        for (l in nameLines) { c.drawText(l, left, y, name); y += 6.6f * u }
        y += -6.6f * u + 4.2f * u
        for (l in positionLines) { c.drawText(l, left, y, position); y += 3.6f * u }
        if (showCompany) {
            c.drawText(ellipsize(contact.company.trim(), company, maxW), left, y, company)
            y += 3.6f * u
        }
        // Divider: a short gradient capsule.
        val divTop = y - 1.6f * u
        c.drawRoundRect(
            RectF(left, divTop, left + 10 * u, divTop + 0.5f * u),
            0.25f * u, 0.25f * u,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(left, 0f, left + 10 * u, 0f, start, end, Shader.TileMode.CLAMP) },
        )
        y = divTop + 0.5f * u + 2.4f * u - row.ascent()
        val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = start
            style = Paint.Style.STROKE
            strokeWidth = 0.24f * u
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for ((icon, lines) in rowLines) {
            val size = 2.3f * u
            drawIcon(c, icon, left, y + row.ascent() * 0.85f + (size * 0.05f), size, iconPaint)
            for (l in lines) { c.drawText(l, left + 4 * u, y, row); y += lineH }
            y += 1.3f * u
        }
        return bmp
    }

    /** The banner as JPEG, ready to upload as the contact's card photo. */
    fun jpeg(contact: Contact, details: ContactNotes = ContactNotes.parse(contact.notes)): ByteArray {
        val bmp = render(contact, details)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
        bmp.recycle()
        return out.toByteArray()
    }

    private enum class Icon { PHONE, OFFICE, EMAIL, WEB, PIN }

    private fun drawIcon(c: Canvas, icon: Icon, x: Float, top: Float, s: Float, p: Paint) {
        when (icon) {
            Icon.PHONE -> {
                c.drawRoundRect(RectF(x + s * 0.25f, top, x + s * 0.75f, top + s), s * 0.12f, s * 0.12f, p)
                c.drawLine(x + s * 0.43f, top + s * 0.82f, x + s * 0.57f, top + s * 0.82f, p)
            }
            Icon.OFFICE -> {
                c.drawRect(RectF(x + s * 0.15f, top + s * 0.05f, x + s * 0.85f, top + s), p)
                for (row in 0..1) for (col in 0..1) {
                    val wx = x + s * (0.33f + col * 0.24f)
                    val wy = top + s * (0.25f + row * 0.28f)
                    c.drawPoint(wx, wy, p)
                }
            }
            Icon.EMAIL -> {
                c.drawRect(RectF(x, top + s * 0.18f, x + s, top + s * 0.86f), p)
                val path = Path().apply {
                    moveTo(x, top + s * 0.18f)
                    lineTo(x + s / 2, top + s * 0.55f)
                    lineTo(x + s, top + s * 0.18f)
                }
                c.drawPath(path, p)
            }
            Icon.WEB -> {
                val cx = x + s / 2
                val cy = top + s / 2
                c.drawCircle(cx, cy, s / 2, p)
                c.drawOval(RectF(cx - s * 0.2f, top, cx + s * 0.2f, top + s), p)
                c.drawLine(x, cy, x + s, cy, p)
            }
            Icon.PIN -> {
                val cx = x + s / 2
                val path = Path().apply {
                    moveTo(cx, top + s)
                    cubicTo(cx - s * 0.55f, top + s * 0.5f, cx - s * 0.45f, top, cx, top)
                    cubicTo(cx + s * 0.45f, top, cx + s * 0.55f, top + s * 0.5f, cx, top + s)
                    close()
                }
                c.drawPath(path, p)
                c.drawCircle(cx, top + s * 0.36f, s * 0.12f, p)
            }
        }
    }

    private fun text(size: Float, color: Int, face: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = face
    }

    /** Words wrapped to [maxWidth], at most [maxLines] (the last one cut with "…"). */
    private fun wrap(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val lines = mutableListOf<String>()
        var current = ""
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
                current = candidate
            } else {
                lines += current
                current = word
            }
        }
        if (current.isNotEmpty()) lines += current
        if (lines.size <= maxLines) return lines.map { ellipsize(it, paint, maxWidth) }
        val kept = lines.take(maxLines).toMutableList()
        kept[maxLines - 1] = ellipsize(lines.drop(maxLines - 1).joinToString(" ") + "…", paint, maxWidth)
        return kept
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var t = text.trimEnd('…')
        while (t.isNotEmpty() && paint.measureText("$t…") > maxWidth) t = t.dropLast(1)
        return "${t.trimEnd()}…"
    }
}

/** The banner's colours and initials: plain Kotlin, so tests can check them. */
object BannerStyle {

    /** The dark card-design gradients (same order as iOS `CardTheme`). */
    val gradients = listOf(
        "#1e3a8a" to "#2563eb", // corporate
        "#0891b2" to "#2563eb", // ocean
        "#166534" to "#22c55e", // forest
        "#4338ca" to "#818cf8", // indigo
        "#0d9488" to "#2dd4bf", // teal
        "#b91c1c" to "#ef4444", // crimson
        "#1e293b" to "#0ea5e9", // midnight
        "#0284c7" to "#38bdf8", // sky
        "#27272a" to "#52525b", // graphite
        "#6a47f5" to "#f86e59", // modern
    )

    private val skipWords = setOf("pte", "ltd", "the", "of", "and", "&", "inc", "llc", "co", "corp", "sdn", "bhd")

    /** A stable colour pair per company (else per name), as on iOS. */
    fun palette(company: String, name: String): Pair<String, String> {
        val seed = company.trim().ifEmpty { name.trim() }.lowercase()
        var hash = 7L
        seed.codePoints().forEach { cp -> hash = (hash * 31 + cp) and 0x7fffffff }
        return gradients[(hash % gradients.size).toInt()]
    }

    /** "Kwong Wai Shiu Hospital" → "KWSH"; "Acme Pte Ltd" → "A". Company first, else the name. */
    fun initials(company: String, name: String): String {
        val source = company.trim().ifEmpty { name.trim() }
        val words = source.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it.lowercase() !in skipWords }
        val letters = words.mapNotNull { w -> w.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() }
        return letters.take(4).joinToString("").ifEmpty { "?" }
    }

    fun argb(hex: String): Int = (0xFF000000L or hex.removePrefix("#").toLong(16)).toInt()
}
