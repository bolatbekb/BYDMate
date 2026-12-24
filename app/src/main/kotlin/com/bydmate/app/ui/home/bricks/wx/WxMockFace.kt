@file:Suppress("TooManyFunctions") // the mockup face split into small composables by part

package com.bydmate.app.ui.home.bricks.wx

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.ui.home.bricks.amPmText
import com.bydmate.app.ui.home.bricks.wxStamp
import com.bydmate.app.ui.home.bricks.wxUpdatedText
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.bricks.WX_WIDE_H
import com.bydmate.bricks.WX_WIDE_W
import com.bydmate.bricks.WeatherCond
import com.bydmate.bricks.WeatherDay
import com.bydmate.bricks.WeatherIcons
import com.bydmate.bricks.WeatherNow
import com.bydmate.bricks.WeatherPick
import com.bydmate.bricks.WeatherReport
import com.bydmate.bricks.WxAlert
import com.bydmate.bricks.WxArrangement
import com.bydmate.bricks.WxMood
import com.bydmate.bricks.clockParts
import com.bydmate.bricks.tempText
import com.bydmate.bricks.wxAlert
import com.bydmate.bricks.wxArt
import com.bydmate.bricks.wxHourIsDay
import com.bydmate.bricks.wxLocalHour
import com.bydmate.bricks.wxMood
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * What the face draws from: the report, the time, the 12/24 h setting, whether it is stale and whether the place
 * is missing. [at] is «now» at [nowMs] ([wxNowAt]: the report's own, or a stale report's forecast hour); null when
 * no hour covers it — then the face keeps the report's old «now», muted, and shows no chip.
 */
data class WxFaceData(
    val r: WeatherReport, val nowMs: Long, val is24: Boolean, val stale: Boolean, val noPlace: Boolean,
    val at: WeatherNow? = r.now,
) {
    /** The «now» the face draws: [at], else the report's own. */
    val now: WeatherNow get() = at ?: r.now
}

/** The alert chip of [d]: none without a «now» at its time ([WxFaceData.at]). */
internal fun wxFaceAlert(d: WxFaceData): WxAlert? = d.at?.let { wxAlert(d.r, d.nowMs, it) }

/** The mockup box of an arrangement (outer size and padding, mockup px) the face is scaled from. */
internal data class WxRef(val w: Float, val h: Float, val pad: Float)

/**
 * The mockup box each arrangement is designed in: FULL is the mockup card (408 × 258, padding 14); the
 * others are the same parts in the box their sizes need. Height decides on the bricks (they are wider
 * than the mockup; WIDE has the mockup's inner height 230 + 2 × 14 padding, so its parts match FULL's at the
 * same height, and the inner width 600 its one row needs); the width only scales a narrow one down. A ROW
 * with the condition needs more width.
 */
internal fun wxRef(a: WxArrangement, rowCondition: Boolean = false): WxRef = when (a) {
    WxArrangement.FULL -> WxRef(408f, 258f, 14f)
    WxArrangement.WIDE -> WxRef(WX_WIDE_W, WX_WIDE_H, 14f)
    WxArrangement.TALL_HOURS -> WxRef(270f, 300f, 14f)
    WxArrangement.TALL -> WxRef(270f, 220f, 14f)
    WxArrangement.MAIN_PANEL -> WxRef(360f, 150f, 14f)
    WxArrangement.COMPACT -> WxRef(290f, 150f, 14f)
    WxArrangement.ROW -> WxRef(if (rowCondition) 360f else 220f, 100f, 12f)
    WxArrangement.TINY -> WxRef(100f, 106f, 8f)
}

/** Dp per mockup px for a [w] × [h] dp box: the arrangement's box fitted in. */
internal fun wxScale(a: WxArrangement, w: Float, h: Float, rowCondition: Boolean = false): Float {
    val ref = wxRef(a, rowCondition)
    return min(w / ref.w, h / ref.h)
}

/**
 * Mockup px to dp and to FitText sizes at the face's scale; text follows the dp size whatever the font scale.
 * [font]: the home's text font (null: the system one). [minText]: no text smaller than this FitText size
 * (the Graphite home's 19; 0 on the bricks), shrinking to fit included. [icons]: the face's icon style.
 */
private class Px(
    val s: Float, val fontScale: Float, val font: FontFamily?, val minText: Float, val icons: WeatherIcons,
    val title: WxTitleLook?,
) {
    fun text(color: Color, weight: FontWeight, letterSpacing: TextUnit = TextUnit.Unspecified): TextStyle =
        TextStyle(color = color, fontWeight = weight, fontFamily = font, letterSpacing = letterSpacing)
    fun dp(v: Float): Dp = (v * s).dp
    fun sp(v: Float): TextUnit = (v * s / fontScale).sp
    fun fit(v: Float): Float = max(v * s / fontScale / K, minText)
    fun fitMin(v: Float): Float = max(v * s / fontScale / K * MIN_FIT, minText)
}

private const val MIN_FIT = 0.6f
private const val STALE_ICON_ALPHA = 0.55f
private const val HOURS_FULL = 4
private const val HOURS_TALL = 2
private const val HOURS_MAX = 12
private const val HOURS_IDLE_MS = 30_000L

/**
 * WIDE's temperature block at most (mockup px): «Ощущается как −12°» at 12 px (≈ 121); a longer condition
 * shrinks within it instead of squeezing the hour columns.
 */
private const val WIDE_NOW_MAX = 124f

/**
 * The weather face of the owner's mockups (the `.dc.html` files in `tmp/wx-mockups-src`) laid out by [arrangement]:
 * the header (mood dot, «Погода», the alert chip), the hero (animated icon, temperature, condition, «ощущается
 * как»), the side panel (max/min, wind, humidity) and «Сейчас» plus the next hours. A part without data is
 * left out. Stale: muted temperatures and the fetch time instead of «ощущается»; no place: the hint there.
 * [rowCondition] adds the condition to ROW (3×1). [font] is the home's text font (the bricks' skin, Graphite's).
 * [minTextPx]: the smallest text in FitText px (Graphite's 19; none on the bricks). [icons]: the animated art
 * (Graphite's always) or the classic still icons ([wxClassicIconRes]).
 * The card and the glow ([WxGlowLayer]) are the caller's.
 */
@Composable
@Suppress("LongParameterList") // data, layout, font, place, the 3×1 condition, the text floor, the icons, the title
fun WxMockFace(
    d: WxFaceData, arrangement: WxArrangement, font: FontFamily?, modifier: Modifier, rowCondition: Boolean = false,
    minTextPx: Float = 0f, icons: WeatherIcons = WeatherIcons.ANIMATED, titleLook: WxTitleLook? = null,
) {
    BoxWithConstraints(modifier) {
        val ref = wxRef(arrangement, rowCondition)
        val w = if (constraints.hasBoundedWidth) maxWidth.value else ref.w
        val h = if (constraints.hasBoundedHeight) maxHeight.value else ref.h
        val u = Px(wxScale(arrangement, w, h, rowCondition), LocalDensity.current.fontScale, font, minTextPx, icons, titleLook)
        val inner = Modifier.fillMaxSize().padding(u.dp(ref.pad))
        val spread = Arrangement.SpaceBetween
        when (arrangement) {
            WxArrangement.FULL -> Column(inner, verticalArrangement = spread) {
                Header(d, u, chip = true, stack = false)
                Hero(d, u, panel = true, notes = 2)
                Divider(u)
                Hours(d, u, HOURS_FULL)
            }
            WxArrangement.WIDE -> Column(inner) {
                Header(d, u, chip = true, stack = false)
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        HeroIcon(d, u, 88f)
                        Spacer(Modifier.width(u.dp(14f)))
                        NowText(d, u, notes = 2, feels = true, Modifier.widthIn(max = u.dp(WIDE_NOW_MAX)))
                        Spacer(Modifier.width(u.dp(14f)))
                        Panel(d, u)
                        Spacer(Modifier.width(u.dp(14f)))
                        Hours(d, u, HOURS_FULL, Modifier.weight(1f))
                    }
                }
            }
            WxArrangement.TALL_HOURS -> Column(inner, verticalArrangement = spread) {
                Header(d, u, chip = true, stack = true)
                Hero(d, u, panel = false, notes = 2)
                PanelLine(d, u)
                Divider(u)
                Hours(d, u, HOURS_TALL)
            }
            WxArrangement.TALL -> Column(inner, verticalArrangement = spread) {
                Header(d, u, chip = true, stack = true)
                Hero(d, u, panel = false, notes = 2)
                PanelLine(d, u)
            }
            WxArrangement.MAIN_PANEL -> Column(inner, verticalArrangement = spread) {
                Header(d, u, chip = true, stack = false)
                Hero(d, u, panel = true, notes = 1)
            }
            WxArrangement.COMPACT -> Column(inner, verticalArrangement = spread) {
                Header(d, u, chip = false, stack = false)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    HeroIcon(d, u, 88f)
                    Spacer(Modifier.width(u.dp(14f)))
                    NowText(d, u, notes = 1, feels = false, Modifier.weight(1f))
                }
            }
            WxArrangement.ROW -> Row(inner, verticalAlignment = Alignment.CenterVertically) {
                HeroIcon(d, u, 76f)
                Spacer(Modifier.width(u.dp(12f)))
                Temp(d, u, 54f)
                if (rowCondition) {
                    Spacer(Modifier.width(u.dp(12f)))
                    Words(stringResource(wxNameRes(d.now.cond)), u, 15f, WX_TEXT, FontWeight.Medium, Modifier.weight(1f, fill = false))
                }
            }
            WxArrangement.TINY -> Column(
                inner,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                HeroIcon(d, u, 56f)
                Temp(d, u, 28f)
            }
        }
    }
}

// ---- header ----

/** «Погода» in a home's own title look (Graphite: its titles' weight and grey) instead of the face's bold white. */
data class WxTitleLook(val color: Color, val weight: FontWeight)

/** The dot, «Погода» and (with [chip]) the alert chip on the right, or under the title with [stack] when it does not fit. */
@Composable
private fun Header(d: WxFaceData, u: Px, chip: Boolean, stack: Boolean) {
    val alert = if (chip) remember(d) { wxFaceAlert(d) } else null
    val mood = wxMood(d.now.cond, d.now.isDay)
    HeaderLayout(
        u, stack,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MoodDot(mood, u)
                Spacer(Modifier.width(u.dp(8f)))
                val look = u.title
                Words(stringResource(R.string.bricks_title_weather), u, 13f, look?.color ?: WX_TITLE, look?.weight ?: FontWeight.Bold)
            }
        },
        chip = if (alert != null) { { AlertChip(alert, d, u) } } else null,
    )
}

/** Title left, chip right on one 22 px line; with [stack] a chip that does not fit goes under the title, else it shrinks. */
@Composable
private fun HeaderLayout(u: Px, stack: Boolean, title: @Composable () -> Unit, chip: (@Composable () -> Unit)?) {
    Layout(content = { title(); chip?.invoke() }, modifier = Modifier.fillMaxWidth()) { ms, c ->
        val w = c.maxWidth
        val lineH = u.dp(22f).roundToPx()
        val gap = u.dp(10f).roundToPx()
        val t = ms[0].measure(Constraints(maxWidth = w))
        val top = max(lineH, t.height)
        val chipM = ms.getOrNull(1)
        if (chipM == null) {
            layout(w, top) { t.place(0, (top - t.height) / 2) }
        } else {
            val natural = chipM.maxIntrinsicWidth(lineH)
            val oneLine = t.width + gap + natural <= w
            if (oneLine || !stack) {
                val ch = chipM.measure(Constraints(maxWidth = if (oneLine) natural else max(0, w - t.width - gap)))
                val h = max(top, ch.height)
                layout(w, h) {
                    t.place(0, (h - t.height) / 2)
                    ch.place(w - ch.width, (h - ch.height) / 2)
                }
            } else {
                val ch = chipM.measure(Constraints(maxWidth = w))
                val vGap = u.dp(6f).roundToPx()
                layout(w, top + vGap + ch.height) {
                    t.place(0, (top - t.height) / 2)
                    ch.place(0, top + vGap)
                }
            }
        }
    }
}

/** The 7 px mood dot with its 8 px glow (the mockup's box-shadow). */
@Composable
private fun MoodDot(m: WxMood, u: Px) {
    val c = moodDot(m)
    Canvas(Modifier.size(u.dp(7f))) {
        val r = size.minDimension / 2f
        val glow = r + 8f * u.s * density
        if (glow <= 0f) return@Canvas // a zero-size dot: no gradient (its stop r / glow would be NaN)
        drawCircle(
            Brush.radialGradient(
                0f to c.copy(alpha = 0.7f), r / glow to c.copy(alpha = 0.5f), 1f to c.copy(alpha = 0f),
                center = center, radius = glow,
            ),
            radius = glow,
        )
        drawCircle(c, radius = r)
    }
}

/** The alert chip: 22 px pill in the alert's colours, the mockup's glyph and the text. */
@Composable
private fun AlertChip(a: WxAlert, d: WxFaceData, u: Px) {
    val (bg, fg) = alertColors(a)
    Row(
        Modifier.height(u.dp(22f)).clip(RoundedCornerShape(u.dp(11f))).background(bg).padding(horizontal = u.dp(9f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u.dp(5f)),
    ) {
        Glyph(Modifier.size(u.dp(12f))) { alertGlyph(a, fg) }
        Words(wxAlertText(a, d.r, d.is24).text(), u, 11f, fg, FontWeight.Medium)
    }
}

// ---- hero ----

/** The hero icon, the temperature block (up to [notes] small lines) and (with [panel]) the side panel on the right. */
@Composable
private fun Hero(d: WxFaceData, u: Px, panel: Boolean, notes: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        HeroIcon(d, u, 88f)
        Spacer(Modifier.width(u.dp(14f)))
        NowText(d, u, notes, feels = true, Modifier.weight(1f))
        if (panel) {
            Spacer(Modifier.width(u.dp(14f)))
            Panel(d, u)
        }
    }
}

/** The icon of now (animated art), [side] mockup px, with the mockup's drop shadow (0 8 16 @.45); dimmed when stale. */
@Composable
private fun HeroIcon(d: WxFaceData, u: Px, side: Float) {
    val name = stringResource(wxNameRes(d.now.cond))
    ArtIcon(d.now.cond, d.now.isDay, animate = true, u, side, shadowDy = 8f, shadowAlpha = 0.45f, d.stale,
        Modifier.semantics { contentDescription = name })
}

/**
 * The icon of [cond] by day or night in the face's style ([Px.icons]): the art ([animate]d or still), or the
 * classic still icon (multicolour with «Цветные значения», else white). A soft shadow sits under it: CSS
 * drop-shadow has no Compose twin before API 31, so a radial shade stands in.
 */
@Composable
@Suppress("LongParameterList") // condition, day, motion, scale, size, shadow offset and strength, stale, place
private fun ArtIcon(
    cond: WeatherCond, day: Boolean, animate: Boolean, u: Px, side: Float, shadowDy: Float, shadowAlpha: Float,
    stale: Boolean, modifier: Modifier = Modifier,
) {
    val alpha = if (stale) STALE_ICON_ALPHA else 1f
    // built once per size: the hero's shade is not redrawn with its animation (that runs in the icon's own layer)
    val shade = Modifier.drawWithCache {
        val c = Offset(size.width / 2f, size.height / 2f + shadowDy * u.s * density)
        val r = size.minDimension * SHADE_REACH
        val a = shadowAlpha * SHADE_STRENGTH * alpha
        val brush = if (r > 0f) Brush.radialGradient(0f to Color.Black.copy(alpha = a), 1f to Color.Transparent, center = c, radius = r) else null
        onDrawBehind { if (brush != null) drawCircle(brush, radius = r, center = c) }
    }
    val place = modifier.size(u.dp(side)).then(shade)
    if (u.icons == WeatherIcons.CLASSIC) {
        val color = BricksHomeSettings.colorful
        Image(
            painterResource(wxClassicIconRes(cond, day, color)),
            contentDescription = null,
            modifier = place,
            alpha = alpha,
            colorFilter = if (color) null else ColorFilter.tint(WX_TITLE),
        )
    } else {
        WxArtIcon(wxArt(cond, day), animate, place, alpha)
    }
}

private const val SHADE_REACH = 0.48f
private const val SHADE_STRENGTH = 0.6f

/** The temperature (54 px light, −1.5 tracking, line height = size as the mockup's 54 / 54 px), muted when stale. */
@Composable
private fun Temp(d: WxFaceData, u: Px, size: Float, modifier: Modifier = Modifier) {
    val color = if (d.stale) WX_MUTED else WX_TEMP
    val style = u.text(color, FontWeight.Light, u.sp(-1.5f * size / 54f)).copy(lineHeight = 1.em)
    FitText(tempText(d.now.tempC), style, maxSize = u.fit(size), minSize = u.fitMin(size), modifier = modifier)
}

/** Temperature, condition and up to [notes] small lines ([wxNotes]; «Ощущается как N°» only with [feels]). */
@Composable
private fun NowText(d: WxFaceData, u: Px, notes: Int, feels: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(u.dp(3f))) {
        Temp(d, u, 54f)
        Words(stringResource(wxNameRes(d.now.cond)), u, 15f, WX_TEXT, FontWeight.Medium)
        for (note in wxNotes(d, notes, feels)) Words(noteText(note, d), u, 12f, WX_MUTED, FontWeight.Normal)
    }
}

@Composable
private fun noteText(n: WxNote, d: WxFaceData): String = when (n) {
    WxNote.NO_PLACE -> stringResource(R.string.bricks_weather_no_place)
    WxNote.UPDATED -> {
        val stamp = wxStamp(d.r.fetchedAtMs, d.nowMs, ZoneId.systemDefault())
        val clock = clockParts(stamp.at.hour, stamp.at.minute, d.is24).let { amPmText("${it.hours}:${it.minutes}", it.pm) }
        stringResource(R.string.bricks_weather_updated, wxUpdatedText(stamp, clock, Locale.getDefault()))
    }
    WxNote.FEELS -> stringResource(R.string.bricks_wx_feels, tempText(d.now.feelsC ?: d.now.tempC))
}

// ---- side panel ----

/** The side panel: ↑max ↓min, wind, humidity — each row only with its data, the panel only with a row. */
@Composable
private fun Panel(d: WxFaceData, u: Px) {
    val today = remember(d.r, d.nowMs) { WeatherPick.today(d.r, d.nowMs) }
    val wind = windText(d)
    val hum = d.now.humidity?.let { "$it%" }
    if (today == null && wind == null && hum == null) return
    val shape = RoundedCornerShape(u.dp(12f))
    Column(
        Modifier.clip(shape).background(wxVeil(0.035f))
            .border(u.dp(1f), wxVeil(0.05f), shape)
            .padding(horizontal = u.dp(12f), vertical = u.dp(10f)),
        verticalArrangement = Arrangement.spacedBy(u.dp(9f)),
    ) {
        if (today != null) MaxMin(today, d, u)
        if (wind != null) GlyphLine(wind, u) { windGlyph() }
        if (hum != null) GlyphLine(hum, u) { humidityGlyph() }
    }
}

/** The side panel in one line (the tall sizes). */
@Composable
private fun PanelLine(d: WxFaceData, u: Px) {
    val today = remember(d.r, d.nowMs) { WeatherPick.today(d.r, d.nowMs) }
    val wind = windText(d)
    val hum = d.now.humidity?.let { "$it%" }
    if (today == null && wind == null && hum == null) return
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u.dp(14f))) {
        if (today != null) MaxMin(today, d, u)
        if (wind != null) GlyphLine(wind, u) { windGlyph() }
        if (hum != null) GlyphLine(hum, u) { humidityGlyph() }
    }
}

@Composable
private fun windText(d: WxFaceData): String? =
    d.now.windMs?.let { stringResource(R.string.bricks_wx_wind, Math.round(it).toInt()) }

/** «↑27° ↓16°»: the arrows in their colours, the temperatures muted when stale. */
@Composable
private fun MaxMin(today: WeatherDay, d: WxFaceData, u: Px) {
    val color = if (d.stale) WX_MUTED else WX_TEXT
    val style = u.text(color, FontWeight.Medium)
    Row(horizontalArrangement = Arrangement.spacedBy(u.dp(8f))) {
        for ((arrow, tint, t) in listOf(Triple("↑", WX_MAX_ARROW, today.maxC), Triple("↓", WX_MIN_ARROW, today.minC))) {
            val text = buildAnnotatedString {
                withStyle(SpanStyle(color = tint)) { append(arrow) }
                append(tempText(t))
            }
            FitText(text, style, maxSize = u.fit(12f), minSize = u.fitMin(12f), modifier = Modifier)
        }
    }
}

/** A 14 px grey glyph and a 12 px value. */
@Composable
private fun GlyphLine(text: String, u: Px, glyph: DrawScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u.dp(7f))) {
        Glyph(Modifier.size(u.dp(14f)), glyph)
        Words(text, u, 12f, WX_TEXT, FontWeight.Medium)
    }
}

// ---- hours ----

@Composable
private fun Divider(u: Px) {
    Box(Modifier.fillMaxWidth().height(u.dp(1f)).background(wxVeil(0.07f)))
}

/**
 * «Сейчас» and the next hours (3 h apart). When no more than [count] forecast hours are available they share
 * the width equally (the mockup layout); when there are more, the row scrolls horizontally with «Сейчас» plus
 * [count] columns in view, and after [HOURS_IDLE_MS] untouched it eases back to «Сейчас». A missing hour
 * leaves its column empty.
 */
@Composable
private fun Hours(d: WxFaceData, u: Px, count: Int, modifier: Modifier = Modifier) {
    val hours = remember(d.r, d.nowMs) { WeatherPick.nextHours(d.r, d.nowMs, HOURS_MAX) }
    val now = d.now
    val gap = u.dp(6f)
    if (hours.size <= count) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            HourCell(stringResource(R.string.bricks_wx_now), now.cond, now.isDay, tempText(now.tempC), true, d, u, Modifier.weight(1f))
            for (h in hours) {
                HourCell(hourText(wxLocalHour(d.r, h.epochSec), d.is24), h.cond, wxHourIsDay(d.r, h), tempText(h.tempC), false, d, u, Modifier.weight(1f))
            }
            repeat(count - hours.size) { Spacer(Modifier.weight(1f)) }
        }
        return
    }
    val visible = count + 1
    val scroll = rememberScrollState()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val colW = ((maxWidth - gap * (visible - 1)) / visible).coerceAtLeast(0.dp)
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(gap)) {
            HourCell(stringResource(R.string.bricks_wx_now), now.cond, now.isDay, tempText(now.tempC), true, d, u, Modifier.width(colW))
            for (h in hours) {
                HourCell(hourText(wxLocalHour(d.r, h.epochSec), d.is24), h.cond, wxHourIsDay(d.r, h), tempText(h.tempC), false, d, u, Modifier.width(colW))
            }
        }
    }
    // keyed on the stable scroll state (not on isScrollInProgress, which the return animation itself raises):
    // when the user stops scrolling away from «Сейчас», ease back after the idle wait; a new touch restarts it.
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.isScrollInProgress }
            .filter { !it }
            .collectLatest {
                if (scroll.value != 0) {
                    delay(HOURS_IDLE_MS)
                    scroll.animateScrollTo(0)
                }
            }
    }
}

@Composable
@Suppress("LongParameterList") // one hour column: label, condition, day, value, «Сейчас», data, scale, place
private fun HourCell(
    label: String, cond: WeatherCond, day: Boolean, temp: String, now: Boolean, d: WxFaceData, u: Px, modifier: Modifier,
) {
    val shape = RoundedCornerShape(u.dp(12f))
    val box = if (now) {
        Modifier.clip(shape).background(wxVeil(0.05f)).border(u.dp(1f), wxVeil(0.06f), shape)
    } else {
        Modifier
    }
    Column(
        modifier.then(box).padding(top = u.dp(7f), bottom = u.dp(8f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(u.dp(4f)),
    ) {
        Words(label, u, 11f, if (now) WX_NOW_LABEL else WX_MUTED, FontWeight.Medium)
        ArtIcon(cond, day, animate = false, u, 32f, shadowDy = 2f, shadowAlpha = 0.35f, d.stale)
        Words(temp, u, 14f, if (d.stale) WX_MUTED else WX_TITLE, FontWeight.Medium)
    }
}

// ---- text, time, glyphs ----

/** One line of words at [size] mockup px, shrinking to fit. */
@Composable
@Suppress("LongParameterList") // text, scale, size, colour, weight, place
private fun Words(text: String, u: Px, size: Float, color: Color, weight: FontWeight, modifier: Modifier = Modifier) {
    FitText(text, u.text(color, weight), maxSize = u.fit(size), minSize = u.fitMin(size), modifier = modifier)
}

/** The name of a condition. */
@StringRes
internal fun wxNameRes(c: WeatherCond): Int = when (c) {
    WeatherCond.CLEAR -> R.string.bricks_wx_clear
    WeatherCond.PARTLY -> R.string.bricks_wx_partly
    WeatherCond.CLOUDY -> R.string.bricks_wx_cloudy
    WeatherCond.FOG -> R.string.bricks_wx_fog
    WeatherCond.DRIZZLE -> R.string.bricks_wx_drizzle
    WeatherCond.RAIN -> R.string.bricks_wx_rain
    WeatherCond.SHOWERS -> R.string.bricks_wx_showers
    WeatherCond.SLEET -> R.string.bricks_wx_sleet
    WeatherCond.SNOW -> R.string.bricks_wx_snow
    WeatherCond.THUNDER -> R.string.bricks_wx_thunder
    WeatherCond.THUNDER_HAIL -> R.string.bricks_wx_thunder_hail
    WeatherCond.UNKNOWN -> R.string.bricks_wx_unknown
}

/** «15:00», «3 PM» or «下午3» as the system clock is set. */
@Composable
internal fun hourText(hour: Int, is24: Boolean): String {
    val parts = clockParts(hour, 0, is24)
    return amPmText(if (parts.pm == null) "${parts.hours}:${parts.minutes}" else parts.hours, parts.pm)
}

/** A glyph drawn in the mockups' 16 × 16 viewBox, scaled to [modifier]'s square. */
@Composable
private fun Glyph(modifier: Modifier, draw: DrawScope.() -> Unit) {
    Canvas(modifier) {
        val k = size.minDimension / GLYPH_VIEW
        scale(k, k, pivot = Offset.Zero) { draw() }
    }
}

private fun DrawScope.alertGlyph(a: WxAlert, c: Color) {
    val line = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (a) {
        is WxAlert.Storm, WxAlert.Ice -> {
            drawPath(WxGlyphs.triangle, c, style = line)
            drawLine(c, Offset(8f, 6.5f), Offset(8f, 9.4f), 1.6f, StrokeCap.Round)
            drawLine(c, Offset(8f, 11.6f), Offset(8f, 11.7f), 1.6f, StrokeCap.Round)
        }
        WxAlert.Frost -> drawPath(WxGlyphs.thermometer, c, style = line)
        is WxAlert.Precip -> drawPath(WxGlyphs.drop, c)
        is WxAlert.Gusts -> {
            drawPath(WxGlyphs.wind1, c, style = line)
            drawPath(WxGlyphs.wind2, c, style = line)
        }
        is WxAlert.Uv -> {
            drawCircle(c, radius = 3.2f, center = Offset(8f, 8f))
            drawLine(c, Offset(8f, 1.5f), Offset(8f, 3f), 1.6f, StrokeCap.Round)
            drawLine(c, Offset(8f, 13f), Offset(8f, 14.5f), 1.6f, StrokeCap.Round)
            drawLine(c, Offset(1.5f, 8f), Offset(3f, 8f), 1.6f, StrokeCap.Round)
            drawLine(c, Offset(13f, 8f), Offset(14.5f, 8f), 1.6f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.windGlyph() {
    val line = Stroke(width = 1.5f, cap = StrokeCap.Round)
    drawPath(WxGlyphs.wind1, WX_MUTED, style = line)
    drawPath(WxGlyphs.wind2, WX_MUTED, style = line)
}

private fun DrawScope.humidityGlyph() = drawPath(WxGlyphs.drop, WX_MUTED, style = Stroke(width = 1.5f))

/** The mockups' small glyphs (chip and side panel) in their 16 × 16 viewBox, parsed once. */
private object WxGlyphs {
    val triangle: Path = svg("M8 2.2L14.6 13.6H1.4Z")
    val thermometer: Path = svg("M6.5 9.4V3.5a1.5 1.5 0 0 1 3 0v5.9a3 3 0 1 1 -3 0Z")
    val drop: Path = svg("M8 2.5C10.5 5.4 12 7.6 12 9.7a4 4 0 0 1 -8 0C4 7.6 5.5 5.4 8 2.5Z")
    val wind1: Path = svg("M2 6h8.5a2 2 0 1 0 -2 -2")
    val wind2: Path = svg("M2 10h10.5a2 2 0 1 1 -2 2")
    val star: Path = svg("M0 -4Q0 0 4 0Q0 0 0 4Q0 0 -4 0Q0 0 0 -4Z")

    private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()
}

private const val GLYPH_VIEW = 16f

// ---- glow ----

/**
 * The card's weather light under the face (mockup `radial-gradient(circle, c 0%, transparent 65%)` in a round
 * div): the left glow centred at (80, 70) mockup px of the card, the right one 50 px in from the right edge at
 * y 80; the CSS circle runs to the box's farthest corner, so the colour is gone at 65 % of r·√2. A clear night
 * adds the mockup's still stars. Scaled like [WxMockFace] for [arrangement].
 */
@Composable
fun WxGlowLayer(m: WxMood, modifier: Modifier, arrangement: WxArrangement = WxArrangement.FULL) {
    val glows = moodGlow(m)
    val stars = moodStars(m)
    if (glows.isEmpty() && !stars) return
    Canvas(modifier) {
        val s = wxScale(arrangement, size.width / density, size.height / density) * density
        for (g in glows) {
            val c = if (g.right) Offset(size.width - RIGHT_GLOW_IN * s, RIGHT_GLOW_Y * s) else Offset(LEFT_GLOW_X * s, LEFT_GLOW_Y * s)
            val reach = (if (g.right) RIGHT_GLOW_R else LEFT_GLOW_R) * s * sqrt(2f) * GLOW_STOP
            drawCircle(
                Brush.radialGradient(listOf(g.color.copy(alpha = g.alpha), g.color.copy(alpha = 0f)), center = c, radius = reach),
                radius = reach, center = c,
            )
        }
        if (stars) drawStars(s)
    }
}

private fun DrawScope.drawStars(s: Float) {
    for (st in STARS) drawCircle(STAR_DOT, radius = st[2] * s, center = Offset(st[0] * s, st[1] * s), alpha = st[3])
    translate(STAR_X * s, STAR_Y * s) {
        scale(STAR_SCALE * s, STAR_SCALE * s, pivot = Offset.Zero) { drawPath(WxGlyphs.star, STAR_FILL) }
    }
}

private const val LEFT_GLOW_X = -70f + 150f
private const val LEFT_GLOW_Y = -80f + 150f
private const val LEFT_GLOW_R = 150f
private const val RIGHT_GLOW_IN = 140f - 90f
private const val RIGHT_GLOW_Y = -60f + 140f
private const val RIGHT_GLOW_R = 140f
private const val GLOW_STOP = 0.65f

/** FrostyNight's sky: (x, y, r, opacity) of the dots, then the small star. */
private val STARS = listOf(
    floatArrayOf(132f, 22f, 1.1f, 0.55f),
    floatArrayOf(176f, 38f, 0.9f, 0.45f),
    floatArrayOf(214f, 15f, 1.3f, 0.5f),
    floatArrayOf(252f, 30f, 1f, 0.55f),
    floatArrayOf(288f, 18f, 0.8f, 0.4f),
)
private val STAR_DOT = Color(0xFFDDE4FF)
private val STAR_FILL = Color(0xFFE6EBFF)
private const val STAR_X = 196f
private const val STAR_Y = 26f
private const val STAR_SCALE = 0.55f
