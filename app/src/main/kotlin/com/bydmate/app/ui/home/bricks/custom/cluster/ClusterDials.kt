@file:Suppress("TooManyFunctions") // the dials' draw steps, one small function each

package com.bydmate.app.ui.home.bricks.custom.cluster

import com.bydmate.app.ui.skin.isLight
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.skin.family
import com.bydmate.app.ui.theme.SkinPalette
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Tacho
import com.bydmate.bricks.TachoScale
import com.bydmate.bricks.tempText
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The three dials, drawn in the mockup's box ([DW] × [DH] units, fitted and centred): the engine's in front —
 * a solid band and a needle on 0..6000 with its red zone — and the two motors' rings of [SEGS] blades on
 * 0..16000, each on a dark disc with the engine's shadow ([motorDisc]), that go under its rim. Inside each: its
 * name, the revs, «об/мин» and its temperatures; under each, «× 1000 об/мин» in its colour. Over the engine's
 * name, a little to its right, the energy mode (owner 2026-12-08): «EV» in the pack's colour or «PHEV» in the
 * tank's, italic; [terrain] (the off-road mode's name while one is on) mirrors it on the left in green.
 * [animate] off (editing, the catalog): the needle jumps.
 */
@Composable
internal fun ClusterDials(values: Map<String, MetricValue?>, animate: Boolean, modifier: Modifier, terrain: String? = null) {
    val p = SkinState.palette
    val skin = LocalBrickSkin.current
    val textFont = skin.text.family()
    val numFont = (skin.numeric ?: skin.text).family()
    val iceScale = Tacho.scale("phev.rpm") ?: ICE_SCALE
    val motorScale = Tacho.scale("drive.rpmFront") ?: MOTOR_SCALE
    val ice = clusterRpm(values, "phev.rpm")
    val front = clusterRpm(values, "drive.rpmFront")
    val rear = clusterRpm(values, "drive.rpmRear")
    val iceFrac by animateFloatAsState(
        Tacho.fraction(iceScale, ice), if (animate) tween(NEEDLE_MS) else snap(), label = "clusterNeedle",
    )
    val frontFrac = Tacho.fraction(motorScale, front)
    val rearFrac = Tacho.fraction(motorScale, rear)
    val measurer = rememberTextMeasurer(cacheSize = TEXT_CACHE)
    val locale = Locale.getDefault()
    // «мотор 41°»: the number in the shared thermometer's colour (as every skin colours temperatures)
    @Composable
    fun temp(res: Int, key: String): DialTemp {
        val c = clusterNum(values, key)
        val v = c?.let(::tempText) ?: CLUSTER_DASH
        return DialTemp(stringResource(res, v), v, clusterTempColor(key, c))
    }
    val words = DialWords(
        engine = stringResource(R.string.bricks_cluster_engine).uppercase(locale),
        front = stringResource(R.string.bricks_cluster_front).uppercase(locale),
        rear = stringResource(R.string.bricks_cluster_rear).uppercase(locale),
        unit = stringResource(R.string.bricks_cluster_rpm_unit),
        x1000 = stringResource(R.string.bricks_cluster_rpm_x1000).uppercase(locale),
        iceTemps = listOf(temp(R.string.bricks_cluster_coolant, "phev.coolant")),
        frontTemps = listOf(
            temp(R.string.bricks_cluster_motor_t, "drive.motorTempF"),
            temp(R.string.bricks_cluster_inverter_t, "drive.invTempF"),
        ),
        rearTemps = listOf(
            temp(R.string.bricks_cluster_motor_t, "drive.motorTempR"),
            temp(R.string.bricks_cluster_inverter_t, "drive.invTempR"),
        ),
        iceRpm = clusterRpmText(ice, locale),
        frontRpm = clusterRpmText(front, locale),
        rearRpm = clusterRpmText(rear, locale),
        mode = clusterEnergyMode(values["phev.mode"]),
        terrain = terrain?.uppercase(locale),
    )
    val redFrac = iceScale.redFrom?.let { Tacho.fraction(iceScale, it) }
    // the light wave over the rings' echo arcs: only while it may move (not editing, not in the catalog); it changes
    // the arcs' layer alpha only — nothing redraws, nothing recomposes
    val wave = if (animate) {
        rememberInfiniteTransition(label = "clusterEcho").animateFloat(
            0f, 1f, infiniteRepeatable(tween(WAVE_MS, easing = LinearEasing)), label = "clusterEchoWave",
        )
    } else {
        null
    }
    // the layers: the glow, the echo arcs (one layer each), the motors' rings, then the engine over them. Only the glow
    // and the echo arcs are clipped to the dials' place (they reach far past it); the discs' shadows are not — cut at
    // the place's top and bottom they showed a straight edge (owner 2026-12-08); they end in the brick's padding
    Box(modifier) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            Canvas(Modifier.fillMaxSize()) { dialBox()?.let { glows(it, p) } }
            for (k in 1..ECHO_ARCS) {
                Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = clusterEchoAlpha(k, ECHO_ARCS, wave?.value) }) {
                    dialBox()?.let { echoArc(it, k, p) }
                }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            val box = dialBox() ?: return@Canvas
            motorDisc(box, MF, p)
            motorDisc(box, MR, p)
            ring(box, MF, FRONT_FROM, RING_SWEEP, frontFrac, p)
            ring(box, MR, REAR_FROM, -RING_SWEEP, rearFrac, p)
        }
        Canvas(Modifier.fillMaxSize()) {
            val box = dialBox() ?: return@Canvas
            val ink = DialInk(p, textFont, numFont, measurer)
            engineDisc(box, p)
            engineScale(box, iceScale, redFrac, ink)
            engineBand(box, iceFrac, p)
            needle(box, iceFrac, p)
            dialText(box, ink, words)
        }
    }
}

/** The mockup's box fitted and centred in this canvas; null when there is no room. */
private fun DrawScope.dialBox(): DialBox? {
    val k = min(size.width / DW, size.height / DH)
    if (k <= 0f || k.isNaN()) return null
    return DialBox(k, Offset((size.width - DW * k) / 2f, (size.height - DH * k) / 2f))
}

/** The words and numbers drawn on the dials (resolved in composition, drawn in the draw phase). */
private data class DialWords(
    val engine: String, val front: String, val rear: String, val unit: String, val x1000: String,
    val iceTemps: List<DialTemp>, val frontTemps: List<DialTemp>, val rearTemps: List<DialTemp>,
    val iceRpm: String, val frontRpm: String, val rearRpm: String,
    val mode: EnergyMode?, val terrain: String?,
)

/** The mockup's box on the canvas: [k] px per unit, [o] its top-left corner. */
private class DialBox(val k: Float, val o: Offset) {
    fun at(x: Float, y: Float) = Offset(o.x + x * k, o.y + y * k)
    fun at(c: Offset) = at(c.x, c.y)
    fun px(units: Float) = units * k
}

/** What the text of the dials is drawn with. */
private class DialInk(val p: SkinPalette, val text: FontFamily?, val num: FontFamily?, val m: TextMeasurer)

/**
 * The [k]th echo arc of both motors' rings (owner's pick, mockup v4 «Эхо колец»): a thin arc outside each ring on
 * its outer side, further out and sparser with [k] (every other one dotted). Drawn at full colour; its layer's alpha
 * ([clusterEchoAlpha]) fades it and carries the wave.
 */
private fun DrawScope.echoArc(b: DialBox, k: Int, p: SkinPalette) {
    val r = b.px(RING_OUT + k * k * ECHO_GROW + k * ECHO_STEP)
    // a pixel over the mockup's width (owner 2026-12-07: the thin green lines a touch bolder)
    val w = b.px(if (k < ECHO_BOLD_UNTIL) ECHO_W_BOLD else ECHO_W) + ECHO_EXTRA_PX
    val dots = if (k % 2 == 0) PathEffect.dashPathEffect(floatArrayOf(b.px(ECHO_DOT), b.px(ECHO_GAP))) else null
    for ((c, from) in listOf(MF to ECHO_FRONT_FROM, MR to ECHO_REAR_FROM)) {
        val at = b.at(c)
        drawArc(
            p.accentTeal, from, ECHO_SWEEP, false, Offset(at.x - r, at.y - r), Size(r * 2f, r * 2f),
            style = Stroke(w, pathEffect = dots),
        )
    }
}

/**
 * A motor's disc under its ring (owner's pick 2026-12-08, mockup №7 «Диск как у ДВС, без края»): the engine disc's
 * shadow round it and a dark face lit from above, without a rim — the blades are its edge.
 */
private fun DrawScope.motorDisc(b: DialBox, c0: Offset, p: SkinPalette) {
    val c = b.at(c0)
    val r = b.px(RING_OUT)
    discShadowRing(b, c, r, p)
    val face = discFace(p)
    drawCircle(Brush.radialGradient(listOf(p.cardSurfaceElevated, face), b.at(c0.x, c0.y - MOTOR_FACE_LIGHT_DY), r), r, c)
}

/**
 * The shadow ring round a disc of radius [r] at [c], fading out past its edge. On a light scheme a narrow faint one in
 * the text's tone: the wide grey ring read as dirt round the dials on a white card (2026-12-12).
 */
private fun DrawScope.discShadowRing(b: DialBox, c: Offset, r: Float, p: SkinPalette) {
    val shadow = r + b.px(if (p.isLight) LIGHT_SHADOW else SHADOW)
    val color = discShadow(p)
    drawCircle(
        Brush.radialGradient(0f to color, r / shadow to color, 1f to Color.Transparent, center = c, radius = shadow),
        shadow, c,
    )
}

/**
 * The discs on a light scheme (mockup 2026-12-09-cluster-light): a soft shadow in the text's tone instead of black, a
 * light face (white lit from above into the sunken background) instead of a darkened card; dark ticks and needle.
 */
internal fun discShadow(p: SkinPalette): Color =
    if (p.isLight) p.textPrimary.copy(alpha = LIGHT_SHADOW_ALPHA) else Color.Black.copy(alpha = SHADOW_ALPHA)

private fun discFace(p: SkinPalette): Color = if (p.isLight) p.navyDeep else lerp(p.cardSurface, Color.Black, FACE_DARK)

/** The soft light behind the dials: warm behind the engine, cool behind the motors. */
private fun DrawScope.glows(b: DialBox, p: SkinPalette) {
    fun glow(c: Offset, r: Float, color: Color) {
        val at = b.at(c)
        drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), at, b.px(r)), b.px(r), at)
    }
    glow(MF, GLOW_MOTOR_R, p.accentTeal.copy(alpha = GLOW_MOTOR_ALPHA))
    glow(MR, GLOW_MOTOR_R, p.accentTeal.copy(alpha = GLOW_MOTOR_ALPHA))
    glow(ICE, GLOW_ICE_R, p.accentOrange.copy(alpha = GLOW_ICE_ALPHA))
}

/**
 * A motor's ring: [SEGS] blades from [from]° over [sweep]° (negative: counter-clockwise), lit to [frac]. Drawn
 * before the engine's disc, which covers the inner side.
 */
@Suppress("LongParameterList") // one ring: its centre, its arc, its share and the colours
private fun DrawScope.ring(b: DialBox, c: Offset, from: Float, sweep: Float, frac: Float, p: SkinPalette) {
    val lit = clusterLit(frac, SEGS)
    val center = b.at(c)
    val r0 = b.px(RING_IN)
    val r1 = b.px(RING_OUT)
    val w = b.px(SEG_W)
    val on = Brush.horizontalGradient(listOf(p.accentTeal.copy(alpha = SEG_ROOT_ALPHA), p.accentTeal), center.x + r0, center.x + r1)
    val off = p.textPrimary.copy(alpha = OFF_ALPHA)
    val blade = bladePath(center, r0, r1, w)
    for (i in 0 until SEGS) {
        rotate(from + (i + 0.5f) * sweep / SEGS, center) {
            when {
                i < lit -> drawPath(blade, on)
                else -> drawPath(blade, off)
            }
        }
    }
}

/** One blade lying along the x axis from [r0] to [r1] off [c], [w] wide, its outer corner cut. */
private fun bladePath(c: Offset, r0: Float, r1: Float, w: Float): Path {
    val cut = min(w * BLADE_CUT, (r1 - r0) * BLADE_CUT_MAX)
    return Path().apply {
        moveTo(c.x + r0, c.y - w / 2f)
        lineTo(c.x + r1 - cut, c.y - w / 2f)
        lineTo(c.x + r1, c.y - w / 2f + cut)
        lineTo(c.x + r1, c.y + w / 2f)
        lineTo(c.x + r0, c.y + w / 2f)
        close()
    }
}

/** The engine's disc over the motors: a shadow ring round it, a dark face lit from above, a thin warm rim. */
private fun DrawScope.engineDisc(b: DialBox, p: SkinPalette) {
    val c = b.at(ICE)
    val r = b.px(ICE_R)
    discShadowRing(b, c, r, p)
    val face = discFace(p)
    drawCircle(Brush.radialGradient(listOf(p.cardSurfaceElevated, face), b.at(ICE.x, ICE.y - FACE_LIGHT_DY), r), r, c)
    drawCircle(p.accentOrange.copy(alpha = RIM_ALPHA), r, c, style = Stroke(b.px(RIM_W)))
}

/** The engine's ticks (a long one with its number every 1000), the red zone from [redFrac] to the end. */
private fun DrawScope.engineScale(b: DialBox, s: TachoScale, redFrac: Float?, ink: DialInk) {
    val c = b.at(ICE)
    val majors = ((s.max - s.min) / s.majorStep).toInt().coerceAtLeast(1)
    val n = majors * MINOR_PER_MAJOR
    val light = ink.p.isLight
    val major = if (light) ink.p.textPrimary else lerp(ink.p.accentOrange, Color.White, MAJOR_MIX)
    val minor = if (light) ink.p.textMuted else ink.p.accentOrange.copy(alpha = MINOR_ALPHA)
    val label = TextStyle(color = ink.p.textMuted, fontFamily = ink.num, fontWeight = FontWeight.SemiBold, fontSize = (b.px(TICK_TEXT)).toSp())
    for (i in 0..n) {
        val a = Math.toRadians((Tacho.START_DEG + Tacho.SWEEP_DEG * i / n).toDouble())
        val isMajor = i % MINOR_PER_MAJOR == 0
        val r0 = b.px(if (isMajor) TICK_MAJOR_IN else TICK_IN)
        val r1 = b.px(TICK_OUT)
        val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
        drawLine(if (isMajor) major else minor, c + dir * r0, c + dir * r1, b.px(if (isMajor) TICK_MAJOR_W else TICK_W))
        if (isMajor) {
            val v = (s.min + s.majorStep * i / MINOR_PER_MAJOR) / s.labelDiv
            centred(ink.m, v.toInt().toString(), label, c + dir * b.px(TICK_LABEL_R))
        }
    }
    if (redFrac != null && redFrac < 1f) {
        val r = b.px(RED_R)
        drawArc(
            ink.p.socRed.copy(alpha = RED_ALPHA), Tacho.START_DEG + Tacho.SWEEP_DEG * redFrac, Tacho.SWEEP_DEG * (1f - redFrac),
            false, Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f), style = Stroke(b.px(RED_W)),
        )
    }
}

/** The engine's band: the faint track, then the warm band from the start to the needle. */
private fun DrawScope.engineBand(b: DialBox, frac: Float, p: SkinPalette) {
    val c = b.at(ICE)
    val r = b.px(BAND_R)
    val tl = Offset(c.x - r, c.y - r)
    val box = Size(r * 2f, r * 2f)
    val w = Stroke(b.px(BAND_W))
    drawArc(p.textPrimary.copy(alpha = OFF_ALPHA), Tacho.START_DEG, Tacho.SWEEP_DEG, false, tl, box, style = w)
    if (frac <= 0f) return
    val end = Tacho.START_DEG + Tacho.SWEEP_DEG * frac
    fun pt(deg: Float): Offset {
        val a = Math.toRadians(deg.toDouble())
        return Offset(c.x + cos(a).toFloat() * r, c.y + sin(a).toFloat() * r)
    }
    val brush = Brush.linearGradient(
        listOf(lerp(p.accentOrange, Color.Black, BAND_ROOT_DARK), p.accentOrange, lerp(p.accentOrange, Color.White, BAND_TIP_LIGHT)),
        pt(Tacho.START_DEG), pt(end),
    )
    drawArc(brush, Tacho.START_DEG, end - Tacho.START_DEG, false, tl, box, style = w)
}

/** The needle: a tapered white blade from the band's inside to the rim. */
private fun DrawScope.needle(b: DialBox, frac: Float, p: SkinPalette) {
    val c = b.at(ICE)
    val r0 = b.px(NEEDLE_IN)
    val r1 = b.px(NEEDLE_OUT)
    val w = b.px(NEEDLE_W)
    val path = Path().apply {
        moveTo(c.x + r0, c.y - w)
        lineTo(c.x + r1, c.y - b.px(NEEDLE_TIP))
        lineTo(c.x + r1, c.y + b.px(NEEDLE_TIP))
        lineTo(c.x + r0, c.y + w)
        close()
    }
    rotate(Tacho.START_DEG + Tacho.SWEEP_DEG * frac, c) { drawPath(path, if (p.isLight) p.textPrimary else lerp(p.textPrimary, Color.White, NEEDLE_MIX)) }
}

/** The names, the revs, «об/мин» and the temperatures in the three dials, the scale notes under them. */
private fun DrawScope.dialText(b: DialBox, ink: DialInk, w: DialWords) {
    val p = ink.p
    fun style(size: Float, color: Color, num: Boolean = false, weight: FontWeight = FontWeight.Medium, spacing: Float = 0f) =
        TextStyle(
            color = color, fontSize = b.px(size).toSp(), fontWeight = weight,
            fontFamily = if (num) ink.num else ink.text, letterSpacing = b.px(spacing).toSp(),
        )
    val iceName = style(NAME_TEXT, p.accentOrange, weight = FontWeight.Bold, spacing = NAME_SPACING)
    val motorName = style(NAME_TEXT, p.accentTeal, weight = FontWeight.SemiBold, spacing = NAME_SPACING)
    val small = style(SMALL_TEXT, p.textSecondary)
    val note = style(NOTE_TEXT, p.textMuted, weight = FontWeight.SemiBold, spacing = NAME_SPACING)
    val motorNote = style(NOTE_TEXT, p.accentTeal, weight = FontWeight.Bold, spacing = NAME_SPACING)
    // the engine
    centred(ink.m, w.engine, iceName, b.at(ICE.x, ICE.y - ICE_NAME_DY), b.px(ICE_TEXT_W))
    centred(ink.m, w.iceRpm, style(ICE_NUM, p.textPrimary, num = true, weight = FontWeight.Light), b.at(ICE.x, ICE.y - ICE_NUM_DY))
    centred(ink.m, w.unit, small, b.at(ICE.x, ICE.y + ICE_UNIT_DY))
    w.iceTemps.forEachIndexed { i, t -> centred(ink.m, t.styled(), small, b.at(ICE.x, ICE.y + ICE_TEMP_DY + i * LINE), b.px(ICE_TEXT_W)) }
    centred(ink.m, w.x1000, style(NOTE_TEXT, p.accentOrange, weight = FontWeight.Bold, spacing = NAME_SPACING), b.at(ICE.x, ICE.y + X1000_DY))
    modeMarks(b, ink, w, iceName)
    // the motors
    for (m in listOf(Motor(MF, w.front, w.frontRpm, w.frontTemps), Motor(MR, w.rear, w.rearRpm, w.rearTemps))) {
        val c = m.c
        centred(ink.m, m.name, motorName, b.at(c.x, c.y - MOTOR_NAME_DY), b.px(MOTOR_TEXT_W))
        centred(ink.m, m.rpm, style(MOTOR_NUM, p.textPrimary, num = true, weight = FontWeight.Light), b.at(c.x, c.y - MOTOR_NUM_DY))
        centred(ink.m, w.unit, small, b.at(c.x, c.y + MOTOR_UNIT_DY))
        m.temps.forEachIndexed { i, t -> centred(ink.m, t.styled(), small, b.at(c.x, c.y + MOTOR_TEMP_DY + i * LINE), b.px(MOTOR_TEXT_W)) }
        // «× 1000 об/мин» as the engine's, in the motors' colour, in the ring's gap between «0» and «16» (owner 2026-12-08)
        centred(ink.m, w.x1000, motorNote, b.at(c.x, c.y + ENDS_DY), b.px(MOTOR_NOTE_W))
    }
    // «0» where a ring starts and «16» where it ends
    val top = Tacho.scale("drive.rpmFront")?.let { (it.max / it.labelDiv).toInt().toString() } ?: "16"
    for ((c, left, right) in listOf(Triple(MF, "0", top), Triple(MR, top, "0"))) {
        centred(ink.m, left, note.copy(color = p.accentTeal), b.at(c.x - ENDS_DX, c.y + ENDS_DY))
        centred(ink.m, right, note.copy(color = p.accentTeal), b.at(c.x + ENDS_DX, c.y + ENDS_DY))
    }
}

/**
 * The energy mode a little above the engine's name and to its right, like a superscript, and the off-road mode
 * mirrored on its left; both italic. Each kept clear of the scale's numbers by a width cap.
 */
private fun DrawScope.modeMarks(b: DialBox, ink: DialInk, w: DialWords, iceName: TextStyle) {
    if (w.mode == null && w.terrain == null) return
    val name = ink.m.measure(w.engine, iceName, maxLines = 1, softWrap = false)
    val nameAt = b.at(ICE.x, ICE.y - ICE_NAME_DY)
    // the marks sit on the name's top edge, overlapping it a little, and start where it ends
    val base = nameAt.y - name.size.height / 2f + b.px(MODE_DROP)
    val half = name.size.width / 2f - b.px(MODE_TUCK)
    fun mark(text: String, color: Color, size: Float, left: Boolean) {
        val style = TextStyle(
            color = color, fontSize = b.px(size).toSp(), fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
            fontFamily = ink.text, letterSpacing = b.px(MODE_SPACING).toSp(),
        )
        val r = ink.m.measure(
            text, style, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
            constraints = Constraints(maxWidth = b.px(MODE_MAX_W).toInt().coerceAtLeast(1)),
        )
        val x = if (left) nameAt.x - half - r.size.width else nameAt.x + half
        drawText(r, topLeft = Offset(x, base - r.size.height))
    }
    w.mode?.let { mark(if (it == EnergyMode.EV) EV_MARK else HEV_MARK, if (it == EnergyMode.EV) ink.p.accentTeal else ink.p.accentOrange, MODE_TEXT, left = false) }
    w.terrain?.let { mark(it, ink.p.accentGreen, TERRAIN_TEXT, left = true) }
}

private data class Motor(val c: Offset, val name: String, val rpm: String, val temps: List<DialTemp>)

/** A temperature line («мотор 41°»): its [text], the [value] in it, and the value's thermometer [color] (null: plain). */
private data class DialTemp(val text: String, val value: String, val color: Color?) {
    /** The line with its value coloured and a touch bolder. */
    fun styled(): AnnotatedString = buildAnnotatedString {
        append(text)
        val at = text.lastIndexOf(value)
        if (color != null && at >= 0) addStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold), at, at + value.length)
    }
}

/** [s] centred on [at] in one line, cut with «…» past [maxW] px when given. */
private fun DrawScope.centred(m: TextMeasurer, s: String, style: TextStyle, at: Offset, maxW: Float? = null) =
    centred(m, AnnotatedString(s), style, at, maxW)

/** [s] (with its own spans) centred on [at] in one line, cut with «…» past [maxW] px when given. */
private fun DrawScope.centred(m: TextMeasurer, s: AnnotatedString, style: TextStyle, at: Offset, maxW: Float? = null) {
    if (s.isEmpty()) return
    val cw = maxW?.toInt()?.coerceAtLeast(1)
    val r = m.measure(
        s, style, overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
        constraints = if (cw != null) Constraints(maxWidth = cw) else Constraints(),
    )
    drawText(r, topLeft = Offset(at.x - r.size.width / 2f, at.y - r.size.height / 2f))
}

// ---- the mockup's geometry (units of its 1280 × 604 frame, moved to this box) ----

private const val DW = 740f
private const val DH = 360f
private val ICE = Offset(370f, 182f)
private val MF = Offset(122f, 230f)
private val MR = Offset(618f, 230f)
private const val ICE_R = 171f
private const val RING_IN = 86f
private const val RING_OUT = 108f
private const val SEG_W = 7.5f
private const val SEGS = 36
private const val FRONT_FROM = 135f
private const val REAR_FROM = 45f
private const val RING_SWEEP = 270f
private const val BLADE_CUT = 0.6f
private const val BLADE_CUT_MAX = 0.3f
private const val SEG_ROOT_ALPHA = 0.35f
private const val GLOW_MOTOR_R = 150f
private const val GLOW_ICE_R = 240f
private const val GLOW_MOTOR_ALPHA = 0.08f
private const val GLOW_ICE_ALPHA = 0.10f
private const val SHADOW = 26f
internal const val LIGHT_SHADOW = 8f
private const val SHADOW_ALPHA = 0.65f
private const val LIGHT_SHADOW_ALPHA = 0.08f
private const val FACE_DARK = 0.45f
private const val FACE_LIGHT_DY = 30f
private const val MOTOR_FACE_LIGHT_DY = 20f
private const val RIM_ALPHA = 0.22f
private const val RIM_W = 1.5f
private const val MINOR_PER_MAJOR = 4
private const val TICK_IN = 148f
private const val TICK_MAJOR_IN = 142f
private const val TICK_OUT = 159f
private const val TICK_W = 1.1f
private const val TICK_MAJOR_W = 2.2f
private const val TICK_LABEL_R = 121f
private const val TICK_TEXT = 12.5f
private const val MAJOR_MIX = 0.6f
private const val MINOR_ALPHA = 0.4f
private const val RED_R = 164f
private const val RED_W = 3f
private const val RED_ALPHA = 0.85f
private const val BAND_R = 136f
private const val BAND_W = 13f
private const val BAND_ROOT_DARK = 0.55f
private const val BAND_TIP_LIGHT = 0.45f
private const val NEEDLE_IN = 102f
private const val NEEDLE_OUT = 163f
private const val NEEDLE_W = 3f
private const val NEEDLE_TIP = 1f
private const val NEEDLE_MIX = 0.8f
private const val NEEDLE_MS = 600
private const val NAME_TEXT = 12.5f
private const val NAME_SPACING = 2.4f
private const val SMALL_TEXT = 13f
private const val NOTE_TEXT = 10.5f
private const val ICE_NUM = 60f
private const val MOTOR_NUM = 34f
private const val LINE = 18f
private const val ICE_TEXT_W = 200f
private const val MOTOR_TEXT_W = 160f
private const val ICE_NAME_DY = 66f
private const val ICE_NUM_DY = 10f
private const val ICE_UNIT_DY = 32f
private const val ICE_TEMP_DY = 54f
private const val X1000_DY = 132f
private const val MOTOR_NAME_DY = 48f
private const val MOTOR_NUM_DY = 16f
private const val MOTOR_UNIT_DY = 12f
private const val MOTOR_TEMP_DY = 34f
private const val ENDS_DX = 86f
private const val ENDS_DY = 96f

/** The motors' «× 1000 об/мин» fits between the ring's «0» and «16». */
private const val MOTOR_NOTE_W = 150f
private const val TEXT_CACHE = 32
private const val MODE_TEXT = 15f
private const val TERRAIN_TEXT = 11f
private const val MODE_SPACING = 0.6f
private const val MODE_DROP = 3f
private const val MODE_TUCK = 4f
private const val MODE_MAX_W = 50f

/** The marks are the same in every language (owner: «EV» / «PHEV»). */
private const val EV_MARK = "EV"
private const val HEV_MARK = "HEV" // the hybrid mode: «HEV», not «PHEV» (owner 2026-12-10)
private const val ECHO_ARCS = 6
private const val ECHO_GROW = 5f
private const val ECHO_STEP = 14f
private const val ECHO_BOLD_UNTIL = 3
private const val ECHO_W_BOLD = 1.4f
private const val ECHO_W = 1f
private const val ECHO_EXTRA_PX = 1f
private const val ECHO_DOT = 2f
private const val ECHO_GAP = 6f
private const val ECHO_FRONT_FROM = 135f
private const val ECHO_REAR_FROM = -45f
private const val ECHO_SWEEP = 90f
private const val WAVE_MS = 4000
private val ICE_SCALE = TachoScale(0.0, 6000.0, 5000.0, 1000.0, 1000)
private val MOTOR_SCALE = TachoScale(0.0, 16000.0, 14000.0, 2000.0, 1000)
