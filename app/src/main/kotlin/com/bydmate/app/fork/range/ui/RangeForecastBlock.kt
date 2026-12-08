package com.bydmate.app.fork.range.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.range.RangeDelta
import com.bydmate.app.fork.range.RangeTableText
import com.bydmate.app.fork.range.RangeVariant
import com.bydmate.app.fork.range.RealRange
import com.bydmate.app.ui.settings.SettingChipRow
import com.bydmate.app.ui.settings.SettingInfoRow
import com.bydmate.app.ui.skin.Text
import com.bydmate.app.ui.theme.TextMuted
import com.bydmate.app.ui.theme.TextPrimary
import com.bydmate.app.ui.theme.TextSecondary

private const val LABEL_W = 1.4f
private const val NUM_W = 1f
private const val RATE_W = 2.6f

/**
 * «Мой автомобиль» › «Прогноз запаса хода»: Variant A and Variant B side by side with the car, their divergence,
 * the history behind them and the home's choice. [hasFuelCar] false → only the electric column, no selector.
 * fork-local.
 */
@Composable
fun RangeForecastBlock(
    reserveText: String,
    tankText: String,
    hasFuelCar: Boolean,
    vm: RangeForecastViewModel = hiltViewModel(),
) {
    LaunchedEffect(reserveText, tankText) { vm.setInputs(reserveText, tankText) }
    val table by vm.table.collectAsStateWithLifecycle()
    val variant by vm.variant.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val fuel = hasFuelCar || table?.liveFuelPercent != null

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SettingInfoRow(
            title = stringResource(R.string.range_forecast_title),
            description = stringResource(if (fuel) R.string.range_forecast_hint else R.string.range_forecast_hint_ev),
        )
        val c = table?.comparison
        val raw = table?.raw
        val kwh = RangeTableText.per100(raw?.kwhPerKm, locale)
        TableRow(
            "", fuel, TextMuted,
            stringResource(R.string.range_forecast_col_ev), stringResource(R.string.range_forecast_col_fuel),
            stringResource(R.string.range_forecast_col_total), stringResource(R.string.range_forecast_col_rate),
        )
        RangeRow(stringResource(R.string.range_forecast_row_a), c?.a, fuel, rate(kwh, RangeTableText.per100(raw?.lPerKm, locale), fuel))
        if (fuel) {
            RangeRow(stringResource(R.string.range_forecast_row_b), c?.b, fuel, rate(kwh, RangeTableText.per100(raw?.lPerKmB, locale), fuel))
        }
        RangeRow(stringResource(R.string.range_forecast_row_car), c?.car, fuel, "")
        val recent = table?.recent
        c?.recent?.let { row ->
            RangeRow(
                stringResource(R.string.range_forecast_row_recent), row, fuel,
                rate(
                    RangeTableText.per100(recent?.electricKwh100?.div(PER_100), locale),
                    RangeTableText.per100(recent?.fuelL100?.div(PER_100), locale), fuel,
                ),
            )
        }
        Text(
            stringResource(R.string.range_forecast_divergence), color = TextMuted, fontSize = 12.sp,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp),
        )
        DeltaRow(stringResource(R.string.range_forecast_row_a), c?.aVsCar, fuel, withPct = true)
        if (fuel) {
            DeltaRow(stringResource(R.string.range_forecast_row_b), c?.bVsCar, fuel, withPct = true)
            DeltaRow(stringResource(R.string.range_forecast_row_between), c?.bVsA, fuel, withPct = false)
        }
        c?.recentVsCar?.let { DeltaRow(stringResource(R.string.range_forecast_row_recent), it, fuel, withPct = true) }
        Text(
            history(raw?.evKmSeen, raw?.iceKmSeen, raw?.iceKmSeenB, fuel),
            color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp),
        )
        if (c?.recent != null) {
            Text(
                stringResource(R.string.range_forecast_hint_recent),
                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp,
            )
        }
        if (fuel) {
            val options = RangeVariant.entries
            SettingChipRow(
                title = stringResource(R.string.range_forecast_show_on_home),
                options = options.map { stringResource(if (it == RangeVariant.A) R.string.range_forecast_row_a else R.string.range_forecast_row_b) },
                selectedIndex = options.indexOf(variant),
                onSelect = { vm.select(options[it]) },
            )
        }
    }
}

@Composable
private fun rate(kwh: String?, litres: String?, fuel: Boolean): String {
    val k = stringResource(R.string.range_forecast_kwh100, kwh ?: RangeTableText.UNKNOWN)
    if (!fuel) return k
    return k + " · " + stringResource(R.string.range_forecast_l100, litres ?: RangeTableText.UNKNOWN)
}

@Composable
private fun history(evKm: Double?, iceKm: Double?, iceKmB: Double?, fuel: Boolean): String {
    val ev = evKm?.let(RangeTableText::km) ?: RangeTableText.UNKNOWN
    return if (fuel) {
        stringResource(
            R.string.range_forecast_history, ev,
            iceKm?.let(RangeTableText::km) ?: RangeTableText.UNKNOWN,
            iceKmB?.let(RangeTableText::km) ?: RangeTableText.UNKNOWN,
        )
    } else {
        stringResource(R.string.range_forecast_history_ev, ev)
    }
}

/** The car gives its recent consumption per 100 km; the table's formatter takes per km. */
private const val PER_100 = 100.0

@Composable
private fun km(text: String): String =
    if (text == RangeTableText.UNKNOWN) text else stringResource(R.string.range_forecast_km, text)

@Composable
private fun RangeRow(label: String, r: RealRange?, fuel: Boolean, rate: String) {
    TableRow(
        label, fuel, TextPrimary,
        km(RangeTableText.plain(r?.evKm)), km(RangeTableText.plain(r?.fuelKm)), km(RangeTableText.plain(r?.totalKm)), rate,
    )
}

@Composable
private fun DeltaRow(label: String, d: RangeDelta?, fuel: Boolean, withPct: Boolean) {
    val pct = if (withPct && d?.pct != null) stringResource(R.string.range_forecast_percent, RangeTableText.signed(d.pct)) else ""
    TableRow(
        label, fuel, TextSecondary,
        km(RangeTableText.signed(d?.evKm)), km(RangeTableText.signed(d?.fuelKm)), km(RangeTableText.signed(d?.totalKm)), pct,
    )
}

/** One table line: label, Электро, [Бензин, Всего,] and the wide last cell. Without fuel only the electric column. */
@Suppress("LongParameterList") // one argument per column
@Composable
private fun TableRow(label: String, fuel: Boolean, color: Color, ev: String, fuelKm: String, total: String, last: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Cell(label, LABEL_W, TextSecondary, TextAlign.Start)
        Cell(ev, NUM_W, color, TextAlign.End)
        if (fuel) {
            Cell(fuelKm, NUM_W, color, TextAlign.End)
            Cell(total, NUM_W, color, TextAlign.End)
        }
        Cell(last, RATE_W, if (color == TextPrimary) TextSecondary else color, TextAlign.Start, start = 16.dp)
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    color: Color,
    align: TextAlign,
    start: androidx.compose.ui.unit.Dp = 0.dp,
) {
    Text(
        text, color = color, fontSize = 13.sp, textAlign = align, maxLines = 1,
        modifier = Modifier.weight(weight).padding(start = start),
    )
}

