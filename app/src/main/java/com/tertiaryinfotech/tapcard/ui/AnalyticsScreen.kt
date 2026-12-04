package com.tertiaryinfotech.tapcard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAddAlt1
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tertiaryinfotech.tapcard.model.AnalyticsTotals
import com.tertiaryinfotech.tapcard.model.CardStats
import com.tertiaryinfotech.tapcard.ui.theme.BrandBlue
import com.tertiaryinfotech.tapcard.ui.theme.DisplayFontFamily
import com.tertiaryinfotech.tapcard.vm.CardViewModel

private val StatBlue = Color(0xFF2563EB)
private val StatViolet = Color(0xFF7C3AED)
private val StatGreen = Color(0xFF059669)

/** Cycled across the breakdown bars so each metric reads distinctly. */
private val BarPalette = listOf(
    Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFF059669), Color(0xFFF59E0B),
    Color(0xFF0891B2), Color(0xFFEC4899), Color(0xFFEA580C), Color(0xFF6366F1),
)

private val StatAmber = Color(0xFFF59E0B)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(vm: CardViewModel) {
    val data = vm.analytics

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (!vm.isAuthenticated) {
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp, vertical = 20.dp)) {
                TabHeader(vm, "Analytics")
                SignedOutState(
                    icon = Icons.Filled.BarChart,
                    title = "See how your card performs",
                    message = "Sign in to track views, taps and leads on your published cards.",
                    onSignIn = vm::openAuth,
                )
            }
            return@Scaffold
        }

        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { TabHeader(vm, "Analytics", "How your cards are performing") }

            if (data == null) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 60.dp), contentAlignment = Alignment.Center) {
                        if (vm.isAnalyticsLoading) CircularProgressIndicator(color = BrandBlue)
                        else EmptyAnalytics { vm.cards.firstOrNull()?.let(vm::openShare) }
                    }
                }
                return@LazyColumn
            }

            val totals = data.totals
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("Views", totals.views, Icons.Filled.Visibility, StatBlue, Modifier.weight(1f))
                        StatCard("Taps", totals.taps, Icons.Filled.TouchApp, StatViolet, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("Leads", totals.leads, Icons.Filled.PersonAddAlt1, StatGreen, Modifier.weight(1f))
                        StatCard("Contacts", totals.contacts, Icons.Filled.Groups, StatAmber, Modifier.weight(1f))
                    }
                }
            }
            item { LastThirtyDays(data.recent) }

            if (data.cards.isNotEmpty()) {
                item { SectionLabel("By card") }
                items(data.cards, key = { it.id.ifBlank { it.slug } }) { card -> CardStatRow(card) }
            }

            val events = data.byType.entries.filter { it.value > 0 }.sortedByDescending { it.value }
            if (events.isNotEmpty()) {
                item { SectionLabel("By event") }
                item { BreakdownBars(events.map { data.label(it.key) to it.value }) }
            }
            item {
                Text(
                    "Views and taps are counted on your card's web page. A WhatsApp QR opens WhatsApp directly, " +
                        "so its scans can't be counted; the Card link QR's are.",
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            if (totals.views == 0 && totals.taps == 0 && totals.leads == 0) {
                item { EmptyAnalytics { vm.cards.firstOrNull()?.let(vm::openShare) } }
            }
        }
    }
}

// ─── Last 30 days ────────────────────────────────────────────────────────────────
@Composable
private fun LastThirtyDays(recent: AnalyticsTotals) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(6.dp))
            Text(
                "Last 30 days",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            RecentFigure("Views", recent.views, Modifier.weight(1f))
            RecentFigure("Taps", recent.taps, Modifier.weight(1f))
            RecentFigure("Leads", recent.leads, Modifier.weight(1f))
            RecentFigure("Contacts", recent.contacts, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RecentFigure(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ─── Stat card ───────────────────────────────────────────────────────────────────
@Composable
private fun StatCard(label: String, value: Int, icon: ImageVector, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            value.toString(),
            color = MaterialTheme.colorScheme.onSurface,
            fontFamily = DisplayFontFamily,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label.uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
        )
    }
}

// ─── Breakdown bars ─────────────────────────────────────────────────────────────
@Composable
private fun BreakdownBars(items: List<Pair<String, Int>>) {
    val max = (items.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items.forEachIndexed { index, (label, count) ->
            val color = BarPalette[index % BarPalette.size]
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text(count.toString(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
                }
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(color.copy(alpha = 0.14f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(count / max.toFloat())
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color),
                    )
                }
            }
        }
    }
}

// ─── Per-card performance ────────────────────────────────────────────────────────
@Composable
private fun CardStatRow(card: CardStats) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .padding(16.dp),
    ) {
        Text(
            card.name.ifBlank { if (card.slug.isNotBlank()) "/c/${card.slug}" else "Untitled card" },
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (card.slug.isNotBlank()) {
            Text("/c/${card.slug}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiniStat("Views", card.views, Modifier.weight(1f))
            MiniStat("Taps", card.taps, Modifier.weight(1f))
            MiniStat("Leads", card.leads, Modifier.weight(1f))
        }
    }
}

@Composable
private fun MiniStat(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(value.toString(), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(
            label.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ─── Empty state ─────────────────────────────────────────────────────────────────
@Composable
private fun EmptyAnalytics(onShare: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 40.dp, start = 8.dp, end = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("No activity yet", fontWeight = FontWeight.Bold, fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            "Share your card to start collecting views, taps and leads — they'll show up here.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        PrimaryButton("Share your card", icon = Icons.Filled.Share, onClick = onShare)
    }
}
