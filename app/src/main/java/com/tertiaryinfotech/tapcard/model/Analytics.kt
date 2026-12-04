package com.tertiaryinfotech.tapcard.model

import kotlinx.serialization.Serializable

/** Headline counts: on the user's cards (views, taps) and the people captured (leads, contacts). */
@Serializable
data class AnalyticsTotals(
    val views: Int = 0,
    val taps: Int = 0,
    val leads: Int = 0,
    val contacts: Int = 0,
)

/** Per-card performance row. */
@Serializable
data class CardStats(
    val id: String = "",
    val name: String = "",
    val slug: String = "",
    val views: Int = 0,
    val taps: Int = 0,
    val leads: Int = 0,
)

/**
 * Card-performance summary — mirrors GET /api/mobile/analytics (the same
 * numbers as the web's /analytics). `byType` maps raw event names (VIEW,
 * QR_SCAN, …) to counts; `labels` gives their display names.
 */
@Serializable
data class AnalyticsSummary(
    val totals: AnalyticsTotals = AnalyticsTotals(),
    /** Null from servers before 1.7.0, which sent only [last30dViews]. */
    val last30d: AnalyticsTotals? = null,
    val last30dViews: Int = 0,
    val byType: Map<String, Int> = emptyMap(),
    val labels: Map<String, String> = emptyMap(),
    val cards: List<CardStats> = emptyList(),
) {
    val recent: AnalyticsTotals get() = last30d ?: AnalyticsTotals(views = last30dViews)

    /** Display name for an event type: the server's, else ours. */
    fun label(type: String): String =
        labels[type]?.takeIf { it.isNotBlank() } ?: FALLBACK_LABELS[type]
            ?: type.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

    companion object {
        val FALLBACK_LABELS = mapOf(
            "VIEW" to "Card views", "QR_SCAN" to "QR scans", "WHATSAPP_CLICK" to "WhatsApp clicks",
            "VCF_DOWNLOAD" to "Contact downloads", "EMAIL_CLICK" to "Email clicks",
            "PHONE_CLICK" to "Phone clicks", "WEBSITE_CLICK" to "Website clicks",
            "SOCIAL_CLICK" to "Social clicks", "LEAD_SUBMIT" to "Lead forms sent",
        )
    }
}
