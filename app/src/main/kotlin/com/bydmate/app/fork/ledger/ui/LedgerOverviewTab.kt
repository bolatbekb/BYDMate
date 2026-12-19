package com.bydmate.app.fork.ledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.ledger.domain.ChartBar
import com.bydmate.app.fork.ledger.domain.LedgerOverview
import com.bydmate.app.fork.ledger.domain.Overview
import com.bydmate.app.fork.ledger.domain.SummaryPeriod
import com.bydmate.app.ui.settings.UnitChip
import com.bydmate.app.ui.theme.AccentGreen
import com.bydmate.app.ui.theme.CardSurface
import com.bydmate.app.ui.theme.CardSurfaceElevated
import com.bydmate.app.ui.theme.TextMuted
import com.bydmate.app.ui.theme.TextPrimary
import com.bydmate.app.ui.theme.TextSecondary
import java.time.YearMonth
import kotlin.math.abs

/** Series colours checked for colour-blind separation on dark and on light surfaces (dataviz validator). */
private object SeriesColors {
    private val dark = listOf(Color(0xFF199E70), Color(0xFFD95926), Color(0xFF3987E5))
    private val light = listOf(Color(0xFF13875F), Color(0xFFC4501F), Color(0xFF2F6FD1))
    fun all(): List<Color> = if (CardSurface.luminance() > LIGHT_SURFACE) light else dark
    private const val LIGHT_SURFACE = 0.5f
}

/** The summary's top: period chips, cost-of-ownership tiles, savings, monthly bars and cost per km. */
@Composable
internal fun LedgerOverviewSection(state: LedgerUiState, fmt: LedgerFmt) {
    var period by rememberSaveable { mutableStateOf(SummaryPeriod.YEAR) }
    var savedOpen by rememberSaveable { mutableStateOf(false) }
    val now = YearMonth.now()
    val baseline = state.iceBaseline
    val o = remember(state.months, period, baseline, now) { LedgerOverview.build(state.months, period, now, baseline) }
    val cur = state.currencySymbol
    fun money(v: Double) = "${fmt.whole(v)}\u00A0$cur"

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            SummaryPeriod.MONTH to R.string.ledger_period_month,
            SummaryPeriod.YEAR to R.string.ledger_period_year,
            SummaryPeriod.ALL to R.string.ledger_period_all,
        ).forEach { (p, res) -> UnitChip(stringResource(res), selected = period == p) { period = p } }
    }

    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Tile(stringResource(R.string.ledger_tile_total), money(o.total), periodLabel(period, now, fmt))
        if (period == SummaryPeriod.MONTH) {
            Tile(stringResource(R.string.ledger_tile_prev_month), o.previousMonthTotal?.let(::money) ?: "—", fmt.month(now.minusMonths(1)))
        } else {
            Tile(stringResource(R.string.ledger_tile_avg_month), o.averagePerMonth?.let(::money) ?: "—",
                stringResource(R.string.ledger_tile_months, o.months))
        }
        Tile(stringResource(R.string.ledger_tile_per_km), o.costPerKm?.let { "${fmt.one(it)}\u00A0$cur" } ?: "—",
            stringResource(R.string.ledger_unit_km, fmt.km(o.km)))
        Tile(stringResource(R.string.ledger_tile_forecast), o.forecastYear?.let(::money) ?: "—",
            stringResource(R.string.ledger_tile_forecast_hint))
        SavedTile(o, baseline != null, savedOpen, ::money) { savedOpen = !savedOpen }
    }

    if (savedOpen && o.cumulative.isNotEmpty()) {
        ChartCard(stringResource(R.string.ledger_cum_title)) {
            if (period == SummaryPeriod.MONTH) {
                Text(stringResource(R.string.ledger_cum_last12), color = TextSecondary, fontSize = 12.sp)
            }
            Legend(listOf(AccentGreen to stringResource(R.string.ledger_cum_ours), IceLine to stringResource(R.string.ledger_cum_ice)))
            CumulativeChart(o.cumulative, fmt)
            Text(stringResource(R.string.ledger_saved_note), color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }

    if (o.bars.isNotEmpty()) {
        var selected by remember(o.bars) { mutableStateOf<Int?>(null) }
        val colors = SeriesColors.all()
        val byYear = o.bars.first().month == null
        ChartCard(stringResource(if (byYear) R.string.ledger_chart_years else R.string.ledger_chart_months)) {
            Legend(
                listOf(
                    colors[0] to stringResource(R.string.ledger_col_electricity),
                    colors[1] to stringResource(R.string.ledger_col_fuel),
                    colors[2] to stringResource(R.string.ledger_col_other),
                ),
            )
            val caption = selected?.let { o.bars.getOrNull(it) }?.let { barCaption(it, fmt, ::money, cur) }
            Text(
                caption ?: stringResource(R.string.ledger_chart_tap_hint),
                color = if (caption != null) TextPrimary else TextMuted,
                fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            BarsChart(o.bars, selected, colors, fmt) { i -> selected = if (selected == i) null else i }
        }
        if (o.bars.any { it.costPerKm != null }) {
            ChartCard(stringResource(R.string.ledger_chart_per_km, cur)) {
                PerKmChart(o.bars, selected, fmt)
            }
        }
    }
}

@Composable
private fun periodLabel(p: SummaryPeriod, now: YearMonth, fmt: LedgerFmt): String = when (p) {
    SummaryPeriod.MONTH -> fmt.month(now)
    SummaryPeriod.YEAR -> now.year.toString()
    SummaryPeriod.ALL -> stringResource(R.string.ledger_period_all)
}

@Composable
private fun barCaption(b: ChartBar, fmt: LedgerFmt, money: (Double) -> String, cur: String): String {
    val label = b.month?.let(fmt::month) ?: b.year.toString()
    val perKm = b.costPerKm?.let { " · ${stringResource(R.string.ledger_col_per_km)} ${fmt.one(it)} $cur" }.orEmpty()
    return "$label · ${stringResource(R.string.ledger_col_electricity)} ${money(b.electricity)} · " +
        "${stringResource(R.string.ledger_col_fuel)} ${money(b.fuel)} · ${stringResource(R.string.ledger_col_other)} ${money(b.other)} · " +
        stringResource(R.string.ledger_unit_km, fmt.km(b.km)) + perKm
}

@Composable
private fun RowScope.Tile(title: String, value: String, sub: String) {
    TileBox(Modifier.weight(1f), CardSurfaceElevated) {
        TileTitle(title, TextMuted)
        Text(value, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(sub, color = TextSecondary, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2)
    }
}

@Composable
private fun RowScope.SavedTile(o: Overview, hasBaseline: Boolean, open: Boolean, money: (Double) -> String, onClick: () -> Unit) {
    val saved = o.saved
    val good = saved != null && saved >= 0.0
    val clickable = saved != null && o.cumulative.isNotEmpty()
    TileBox(
        Modifier.weight(1.35f).then(if (clickable) Modifier.clickable(onClick = onClick) else Modifier),
        if (good) AccentGreen.copy(alpha = 0.16f) else CardSurfaceElevated,
    ) {
        TileTitle(stringResource(R.string.ledger_tile_saved), if (good) AccentGreen else TextMuted)
        when {
            saved == null -> Text(
                stringResource(if (hasBaseline) R.string.ledger_tile_saved_no_km else R.string.ledger_tile_saved_no_price),
                color = TextSecondary, fontSize = 13.sp, lineHeight = 17.sp,
            )
            else -> {
                Text(
                    (if (saved < 0) "−" else "") + money(abs(saved)),
                    color = if (good) AccentGreen else TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                )
                Text(
                    stringResource(R.string.ledger_tile_saved_hint, money(o.energy), money(o.iceCost ?: 0.0)),
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2,
                )
                if (clickable) {
                    Text(
                        stringResource(if (open) R.string.ledger_saved_hide else R.string.ledger_saved_show),
                        color = AccentGreen, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun TileBox(modifier: Modifier, bg: Color, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxHeight().background(bg, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) { content() }
}

@Composable
private fun TileTitle(text: String, color: Color) {
    Text(text.uppercase(), color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp, maxLines = 2, lineHeight = 13.sp)
}

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(CardSurfaceElevated, RoundedCornerShape(12.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun Legend(items: List<Pair<Color, String>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        items.forEach { (c, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(c, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(6.dp))
                Text(label, color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
}

