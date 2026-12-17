package com.bydmate.app.ui.graphite

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.bydmate.app.R
import com.bydmate.app.ui.home.HomeData
import com.bydmate.app.ui.home.common.TempKind
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.home.common.tempFraction
import com.bydmate.app.ui.home.common.tempTone

/* ---------------------------------------------------------------- «Температуры» */

@Composable
internal fun TempsCard(data: HomeData, pm25: List<Pm25Side>?, modifier: Modifier) {
    val p = LocalGr.current
    val lang = LocalGrLang.current
    Column(modifier.grCard(p)) {
        // Without the PM2.5 line the columns keep the whole card; with it they end 16 above the line.
        val bottom = if (pm25 != null) 16 else 30
        Row(Modifier.fillMaxWidth().weight(1f)) {
            TempColumn(
                Modifier.weight(1f), bottom, false, R.drawable.gr_ic_tree, lang.words.outside,
                data.outsideTemp?.let { grDec(it.toDouble(), lang = lang) }, data.outsideTemp?.let { tempFraction(TempKind.OUTSIDE, it) },
                p.gradeColor(TempKind.OUTSIDE, data.outsideTemp),
                outsideNote(data.outsideTemp, lang)?.let { Triple(R.drawable.gr_ic_snow, it, p.cold) },
            )
            TempColumn(
                Modifier.weight(1f), bottom, true, R.drawable.gr_ic_seat, lang.words.cabin,
                data.insideTemp?.let { grDec(it.toDouble(), lang = lang) }, data.insideTemp?.let { tempFraction(TempKind.CABIN, it) },
                p.gradeColor(TempKind.CABIN, data.insideTemp),
                cabinNote(data.acAuto, data.acOn, data.acTemp, lang)?.let { Triple(R.drawable.gr_ic_fan, it, p.textTertiary) },
            )
            TempColumn(
                Modifier.weight(1f), bottom, true, R.drawable.gr_ic_battery, stringResource(R.string.home_gr_battery),
                data.batteryTemp?.let { grDec(it.toDouble(), lang = lang) }, data.batteryTemp?.let { tempFraction(TempKind.BATTERY, it) },
                p.gradeColor(TempKind.BATTERY, data.batteryTemp), null,
            )
        }
        if (pm25 != null) Pm25Line(pm25, Modifier.padding(start = px(30), end = px(30), bottom = px(24)))
    }
}

@Composable
private fun TempColumn(
    modifier: Modifier,
    bottom: Int,
    divider: Boolean,
    icon: Int,
    title: String,
    value: String?,
    fraction: Float?,
    fill: Color,
    note: Triple<Int, String, Color>?,
) {
    val p = LocalGr.current
    Column(
        modifier
            .fillMaxHeight()
            .drawBehind {
                if (divider) {
                    val u = px(1).toPx()
                    drawRect(p.divider, Offset(0f, px(30).toPx()), Size(u, size.height - px(30 + bottom).toPx()))
                }
            }
            .padding(start = px(30), top = px(30), end = px(30), bottom = px(bottom)),
    ) {
        Row(Modifier.fillMaxWidth().height(px(34)), verticalAlignment = Alignment.CenterVertically) {
            GrIcon(icon, 24f, p.textTertiary)
            Spacer(Modifier.width(px(12)))
            Text(
                title, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = grStyle(24f, 450, 0.1f, p.textSecondary, tnum = false),
            )
        }
        // the value, its bar and note sit in the middle of the height under the title (owner 2026-12-12: with the side
        // rail the block is taller and they stood at the top over an empty half)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth()) {
            FitText(
                value ?: "—", grStyle(72f, 250, -3f, p.textPrimary), 72f, 52f,
                if (value != null) Modifier.weight(1f, fill = false) else Modifier,
            )
            if (value != null) {
                Text(
                    "°C", maxLines = 1, softWrap = false,
                    style = grStyle(34f, 400, color = p.textSecondary, tnum = false),
                    modifier = Modifier.padding(top = px(10)),
                )
            }
        }
        TempBar(fraction, fill, Modifier.padding(top = px(26)))
        // every column keeps the note's line (an empty one invisible), so the three values stand on one line
        val shown = note ?: Triple(R.drawable.gr_ic_fan, " ", Color.Transparent)
        Row(
            Modifier.padding(top = px(18)).alpha(if (note == null) 0f else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GrIcon(shown.first, 20f, shown.third)
            Spacer(Modifier.width(px(8)))
            Text(
                shown.second, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = grStyle(19f, 400, color = p.textTertiary, tnum = false),
            )
        }
        Spacer(Modifier.weight(1f))
    }
}

/**
 * The PM2.5 line under the temperatures (InsetBox 18, padding 12 × 20): fan + «PM2.5», then
 * «Салон 12 умеренно» / «Снаружи 35 умеренно», µg/m³, the word coloured by its US AQI grade (AqiGrade).
 */
@Composable
private fun Pm25Line(sides: List<Pm25Side>, modifier: Modifier) {
    val p = LocalGr.current
    val lang = LocalGrLang.current
    val light = p.isLight
    val small = grStyle(STRIP_FONT, 400, color = p.textSecondary, tnum = false)
    InsetBox(18f, modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = px(20), vertical = px(12 + STRIP_PAD_EXTRA)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // «PM2.5» at the left edge, the last side at the right one, any between centred (owner 2026-12-12)
            val n = sides.size + 1
            Row(Modifier.weight(PM_LABEL_WEIGHT), horizontalArrangement = stripArrangement(0, n), verticalAlignment = Alignment.CenterVertically) {
                GrIcon(R.drawable.gr_ic_fan, STRIP_ICON, p.textTertiary)
                Spacer(Modifier.width(px(12)))
                Text("PM2.5", maxLines = 1, softWrap = false, style = small)
            }
            sides.forEachIndexed { i, side ->
                // sized by its text, as the range strip: the longer side gets the room, both keep one type size
                val weight = (side.label.length + (side.quality?.length ?: 0) + PM_VALUE_CHARS).toFloat()
                Row(Modifier.weight(weight), horizontalArrangement = stripArrangement(i + 1, n)) {
                    FitText(
                        buildAnnotatedString {
                            append(side.label + " ")
                            withStyle(SpanStyle(color = p.textPrimary, fontWeight = FontWeight(500))) {
                                append(side.value?.let { grInt(it, lang) } ?: NO_DATA)
                            }
                            val grade = side.grade
                            if (grade != null) withStyle(SpanStyle(color = aqiColor(grade, light))) { append(" " + side.quality) }
                        },
                        small, STRIP_FONT, STRIP_MIN_FONT, Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
    }
}

/** Thermometer colour for a temperature bar, tinted to the active scheme: coldDeep/cold (blue) → electric
 *  (green, comfortable) → fuel (amber) → heat (red). Unknown value: electric (the bar stays empty). */
private fun GrPalette.gradeColor(kind: TempKind, c: Int?): Color {
    val tone = c?.let { tempTone(kind, it) } ?: return electric
    val stops = listOf(-1f to coldDeep, -0.5f to cold, 0f to electric, 0.5f to fuel, 1f to heat)
    val t = tone.coerceIn(-1f, 1f)
    for (i in 0 until stops.size - 1) {
        val (lo, loColor) = stops[i]
        val (hi, hiColor) = stops[i + 1]
        if (t <= hi) return lerp(loColor, hiColor, ((t - lo) / (hi - lo)).coerceIn(0f, 1f))
    }
    return heat
}

/** Width of the fill of a bar [width] wide: nothing for an unknown value, else the clamped [fraction] of it. */
internal fun tempFillWidth(width: Float, fraction: Float?): Float =
    if (fraction == null) 0f else width * fraction.coerceIn(0f, 1f)

/**
 * 6 px scale without a knob (it only shows a value, it is not a slider): the whole bar is Track, the fill
 * runs from 0 to the value with round ends. The solid [fill] is the reading's health grade colour
 * (green = OK, amber = watch, red = alarm). Unknown value: the track only.
 */
@Composable
private fun TempBar(fraction: Float?, fill: Color, modifier: Modifier) {
    val p = LocalGr.current
    val eased by animatedValue(fraction, "tempFill")
    Canvas(modifier.fillMaxWidth().height(px(6))) {
        val r = CornerRadius(px(3).toPx())
        drawRoundRect(p.track, size = size, cornerRadius = r)
        val w = tempFillWidth(size.width, if (fraction == null) null else eased)
        if (w > 0f) {
            drawRoundRect(fill, size = Size(w, size.height), cornerRadius = CornerRadius(minOf(r.x, w / 2), minOf(r.y, w / 2)))
        }
    }
}

/** The PM2.5 strip's room: «PM2.5» with its icon as so many characters, and a side's value as so many. */
private const val PM_LABEL_WEIGHT = 9f
private const val PM_VALUE_CHARS = 5

/** A PM2.5 side with no data: a failed or empty read of a sensor that has answered before. */
private const val NO_DATA = "—"
