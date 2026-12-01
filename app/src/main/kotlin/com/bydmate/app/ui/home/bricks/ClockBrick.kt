@file:Suppress("TooManyFunctions") // the clock brick split into small composables by style

package com.bydmate.app.ui.home.bricks

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.R
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.home.graphite.LocalGr
import com.bydmate.app.ui.home.graphite.glowBreath
import com.bydmate.app.ui.home.graphite.grDate
import com.bydmate.app.ui.home.graphite.grStyle
import com.bydmate.app.ui.home.graphite.rememberGrLang
import com.bydmate.app.ui.home.graphite.rememberStepClock
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.ClockParts
import com.bydmate.bricks.ClockShow
import com.bydmate.bricks.ClockStyle
import com.bydmate.bricks.Polar
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.Sun
import com.bydmate.bricks.SunTimes
import com.bydmate.bricks.analog
import com.bydmate.bricks.clockParts
import com.bydmate.bricks.clockShow
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The name of a clock style in the settings (ruling 14). */
@StringRes
internal fun clockStyleRes(s: ClockStyle): Int = when (s) {
    ClockStyle.LINE -> R.string.bricks_clock_line
    ClockStyle.STACKED -> R.string.bricks_clock_stacked
    ClockStyle.ANALOG -> R.string.bricks_clock_analog
    ClockStyle.DOTS -> R.string.bricks_clock_dots
    ClockStyle.GRAPHITE -> R.string.bricks_clock_graphite
}

/** A little past the minute boundary, so the tick never lands a hair before it. */
private const val MINUTE_SLACK_MS = 20L

/**
 * The local time cut to the minute: ticks at each minute boundary while the screen is STARTED (and
 * on coming back), so the brick recomposes once a minute, not more.
 */
@Composable
internal fun rememberMinuteNow(): State<LocalDateTime> {
    val now = remember { mutableStateOf(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val t = LocalDateTime.now()
                val minute = t.truncatedTo(ChronoUnit.MINUTES)
                now.value = minute
                delay(Duration.between(t, minute.plusMinutes(1)).toMillis() + MINUTE_SLACK_MS)
            }
        }
    }
    return now
}

/** The system 12/24-hour setting, re-read at every tick of [minute] (ruling 14). */
@Composable
private fun rememberIs24(minute: LocalDateTime): Boolean {
    val context = LocalContext.current
    return remember(minute, context) { DateFormat.is24HourFormat(context) }
}

/** At most one second-hand redraw per this many ms (about 12 fps): smooth enough, light on the head unit. */
internal const val SMOOTH_FRAME_MS = 83L

/**
 * The wall clock in milliseconds, set on a frame at most every [SMOOTH_FRAME_MS] while [running] and
 * the screen is STARTED. Read `.value` only in a draw lambda, so an update redraws without recomposing.
 */
@Composable
internal fun rememberFrameMillis(running: Boolean): State<Long> {
    val ms = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(running, owner) {
        if (running) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    withFrameMillis { ms.longValue = System.currentTimeMillis() }
                    delay(SMOOTH_FRAME_MS)
                }
            }
        }
    }
    return ms
}

private const val ROUND1 = 10.0

private fun round1(x: Double): Double = (x * ROUND1).roundToLong() / ROUND1

/**
 * «Дата и время» (rulings 14–16): the time in the brick's style, the date line from 2×1 on, and the
 * sunrise/sunset line from S on when the current run has a fix. A size change crossfades.
 */
@Composable
fun ClockBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val style = ClockStyle.of(instance.settings.extra)
    val minute by rememberMinuteNow()
    val is24 = rememberIs24(minute)
    val coords by remember {
        TrackingService.lastLocation
            .map { it?.let { l -> round1(l.latitude) to round1(l.longitude) } }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(null)
    val date = minute.toLocalDate()
    val sun = remember(date, coords) {
        coords?.let { (lat, lon) -> Sun.times(lat, lon, date, ZoneId.systemDefault()) }
    }
    BrickCard {
        AnimatedContent(
            targetState = size,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it.shape },
            label = "clockShape",
        ) { s ->
            ClockFace(s.shape, clockShow(s), style, minute, is24, sun)
        }
    }
}

/** The colours of a clock: the Graphite home's under «Graphite» in the Graphite style, else the skin's. */
private data class ClockColors(val primary: Color, val secondary: Color, val accent: Color)

@Composable
private fun clockColors(style: ClockStyle): ClockColors {
    val p = SkinState.palette
    if (style == ClockStyle.GRAPHITE && LocalBrickSkin.current.graphite) {
        val g = LocalGr.current
        return ClockColors(g.textPrimary, g.textSecondary, g.electric)
    }
    return ClockColors(p.textPrimary, p.textSecondary, p.accentGreen)
}

@Composable
@Suppress("LongParameterList") // what the face shows, all from ClockBrick
private fun ClockFace(
    shape: SizeShape,
    show: ClockShow,
    style: ClockStyle,
    minute: LocalDateTime,
    is24: Boolean,
    sun: SunTimes?,
) {
    val c = clockColors(style)
    val pad = if (shape == SizeShape.TINY) 8.dp else 14.dp
    val time: @Composable (Modifier) -> Unit = { m ->
        if (style.analog) {
            Dial(style, minute, show.secondHand, c, m)
        } else {
            DigitalTime(style, clockParts(minute.hour, minute.minute, is24), shape == SizeShape.TINY, c, m)
        }
    }
    when {
        shape == SizeShape.ROW && style.analog -> Row(
            Modifier.fillMaxSize().padding(pad),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            time(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true))
            DateLine(style, minute, c, Modifier.weight(1f))
        }
        else -> Column(
            Modifier.fillMaxSize().padding(pad),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            time(Modifier.fillMaxWidth().weight(1f))
            if (show.date) DateLine(style, minute, c, Modifier)
            if (show.sun && sun != null) SunLine(sun, is24, style, c)
        }
    }
}

/** The Graphite top bar's date with the weekday ([grDate]). */
@Composable
private fun DateLine(style: ClockStyle, minute: LocalDateTime, c: ClockColors, modifier: Modifier) {
    val text = grDate(minute.toLocalDate(), rememberGrLang())
    FitText(text = text, style = wordStyle(style, c.secondary), maxSize = 26f, minSize = 12f, modifier = modifier)
}

/** «Восход 05:40 · Закат 20:05», «Полярный день/ночь», or nothing for times it could not find. */
@Composable
private fun SunLine(sun: SunTimes, is24: Boolean, style: ClockStyle, c: ClockColors) {
    val am = stringResource(R.string.bricks_clock_am)
    val pm = stringResource(R.string.bricks_clock_pm)
    val language = appLanguage()
    fun fmt(t: LocalTime): String {
        val parts = clockParts(t.hour, t.minute, is24)
        return withAmPm("${parts.hours}:${parts.minutes}", parts.pm?.let { if (it) pm else am }, language)
    }
    val rise = sun.sunrise
    val set = sun.sunset
    val text = when {
        sun.polar == Polar.DAY -> stringResource(R.string.bricks_clock_polar_day)
        sun.polar == Polar.NIGHT -> stringResource(R.string.bricks_clock_polar_night)
        rise != null && set != null ->
            stringResource(R.string.bricks_clock_sunrise, fmt(rise)) + " · " +
                stringResource(R.string.bricks_clock_sunset, fmt(set))
        else -> return
    }
    FitText(text = text, style = wordStyle(style, c.secondary), maxSize = 22f, minSize = 11f, modifier = Modifier)
}

/** Words of the clock: Graphite's type in the Graphite style, else the skin's text font. */
@Composable
private fun wordStyle(style: ClockStyle, color: Color): TextStyle =
    if (style == ClockStyle.GRAPHITE) {
        grStyle(GR_WORD_SIZE, GR_WORD_WEIGHT, color = color, tnum = false)
    } else {
        brickText(color, FontWeight.Medium)
    }

private const val GR_WORD_SIZE = 24f
private const val GR_WORD_WEIGHT = 400
private const val GR_DIGIT_SIZE = 120f
private const val GR_DIGIT_WEIGHT = 300

/** The font size at which [sample] in [style] fills at most [maxW]×[maxH] px. */
private const val PROBE_SP = 100f

@Composable
private fun fitSize(sample: String, style: TextStyle, maxW: Float, maxH: Float): TextUnit {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(sample, style, maxW, maxH, density) {
        val r = measurer.measure(sample, style.copy(fontSize = PROBE_SP.sp), constraints = Constraints())
        val w = r.size.width.toFloat().coerceAtLeast(1f)
        val h = r.size.height.toFloat().coerceAtLeast(1f)
        (PROBE_SP * min(maxW / w, maxH / h)).sp
    }
}

/** The part of the box a 12-hour AM/PM mark takes beside (line) or under (stacked) the digits. */
private const val MARK_SHARE = 0.78f
private const val MARK_SCALE = 0.3f

/**
 * The digits (ruling 14): «line» in one line, «stacked» hours over minutes, «graphite» one line in
 * Graphite's type over a breathing glow. Each group of digits slides when it changes; never seconds.
 */
@Composable
private fun DigitalTime(style: ClockStyle, parts: ClockParts, tiny: Boolean, c: ClockColors, modifier: Modifier) {
    val am = stringResource(R.string.bricks_clock_am)
    val pm = stringResource(R.string.bricks_clock_pm)
    val mark = if (tiny) null else parts.pm?.let { if (it) pm else am }
    val base = if (style == ClockStyle.GRAPHITE) {
        grStyle(GR_DIGIT_SIZE, GR_DIGIT_WEIGHT, color = c.primary)
    } else {
        brickNumber("88:88", GR_DIGIT_SIZE, c.primary, hero = true)
    }.copy(lineHeight = TextUnit.Unspecified) // grStyle's fixed line height would clip the fitted digits
    val glow = if (style == ClockStyle.GRAPHITE) rememberStepClock(true) else null
    BoxWithConstraints(
        modifier.drawBehind {
            if (glow != null) {
                val a = glowBreath(glow.value)
                drawCircle(
                    Brush.radialGradient(listOf(c.accent.copy(alpha = a), Color.Transparent), center, size.minDimension / 2f),
                    radius = size.minDimension / 2f,
                )
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val share = if (mark != null) MARK_SHARE else 1f
        if (style == ClockStyle.STACKED) {
            val st = base.copy(fontSize = fitSize("88", base, w, h * share / 2f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Digits(parts.hours, st)
                Digits(parts.minutes, st)
                if (mark != null) Text(mark, style = st.copy(fontSize = st.fontSize * MARK_SCALE * 2, color = c.secondary))
            }
        } else {
            val st = base.copy(fontSize = fitSize("88:88", base, w * share, h))
            val markStyle = st.copy(fontSize = st.fontSize * MARK_SCALE, color = c.secondary)
            val markFirst = amPmFirst(appLanguage())
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (mark != null && markFirst) Text(mark, style = markStyle)
                Digits(parts.hours, st)
                Text(":", style = st)
                Digits(parts.minutes, st)
                if (mark != null && !markFirst) Text(" $mark", style = markStyle)
            }
        }
    }
}

/** A group of digits that slides up to its next value. */
@Composable
private fun Digits(text: String, style: TextStyle) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) using
                SizeTransform(clip = true)
        },
        label = "clockDigits",
    ) { Text(it, style = style, maxLines = 1, softWrap = false) }
}

private const val TICKS = 12
private const val HOURS_TURN = 12f
private const val MINUTES_TURN = 60f
private const val MS_PER_MINUTE = 60_000f

/**
 * An analog dial (ruling 14): «analog» 12 ticks and 12/3/6/9, «dots» 12 dots. The hour and minute
 * hands move with the minute; the smooth second hand ([seconds]) has its own layer, read per frame
 * in the draw phase only.
 */
@Composable
private fun Dial(style: ClockStyle, minute: LocalDateTime, seconds: Boolean, c: ClockColors, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val numeral = brickText(c.secondary, FontWeight.Medium)
    val frame = rememberFrameMillis(seconds)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) {
            val r = size.minDimension / 2f
            for (i in 0 until TICKS) {
                val a = i / TICKS.toFloat()
                if (style == ClockStyle.DOTS) {
                    drawCircle(c.secondary, radius = r * DOT_R, center = polar(a, r * DOT_AT))
                } else {
                    val major = i % (TICKS / 4) == 0
                    if (!major) drawLine(c.secondary, polar(a, r * TICK_IN), polar(a, r * TICK_OUT), r * TICK_W, StrokeCap.Round)
                }
            }
            if (style == ClockStyle.ANALOG) {
                val ts = numeral.copy(fontSize = (r * NUM_SIZE / density / fontScale).sp)
                listOf("12", "3", "6", "9").forEachIndexed { i, n ->
                    val m = measurer.measure(n, ts)
                    val at = polar(i / 4f, r * NUM_AT)
                    drawText(m, topLeft = Offset(at.x - m.size.width / 2f, at.y - m.size.height / 2f))
                }
            }
            val mins = minute.minute.toFloat()
            val hours = (minute.hour % 12) + mins / MINUTES_TURN
            drawLine(c.primary, center, polar(hours / HOURS_TURN, r * HOUR_LEN), r * HOUR_W, StrokeCap.Round)
            drawLine(c.primary, center, polar(mins / MINUTES_TURN, r * MIN_LEN), r * MIN_W, StrokeCap.Round)
            drawCircle(c.primary, radius = r * HUB_R)
        }
        if (seconds) {
            // its own layer: each update (about 12 a second) redraws only the second hand
            Canvas(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).graphicsLayer()) {
                val r = size.minDimension / 2f
                val a = (frame.value % MS_PER_MINUTE.toLong()) / MS_PER_MINUTE
                drawLine(c.accent, polar(a + 0.5f, r * SEC_TAIL), polar(a, r * SEC_LEN), r * SEC_W, StrokeCap.Round)
                drawCircle(c.accent, radius = r * SEC_HUB)
            }
        }
    }
}

private const val DOT_R = 0.045f
private const val DOT_AT = 0.86f
private const val TICK_IN = 0.80f
private const val TICK_OUT = 0.92f
private const val TICK_W = 0.035f
private const val NUM_SIZE = 0.26f
private const val NUM_AT = 0.80f
private const val HOUR_LEN = 0.50f
private const val HOUR_W = 0.075f
private const val MIN_LEN = 0.74f
private const val MIN_W = 0.05f
private const val HUB_R = 0.07f
private const val SEC_LEN = 0.84f
private const val SEC_TAIL = 0.16f
private const val SEC_W = 0.022f
private const val SEC_HUB = 0.04f

/** The point at [turn] of a full turn (0 = 12 o'clock, clockwise) and [radius] from the centre. */
private fun DrawScope.polar(turn: Float, radius: Float): Offset {
    val rad = turn * 2 * PI - PI / 2
    return Offset(center.x + radius * cos(rad).toFloat(), center.y + radius * sin(rad).toFloat())
}
