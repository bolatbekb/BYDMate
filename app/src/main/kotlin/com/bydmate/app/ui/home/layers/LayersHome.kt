@file:Suppress("TooManyFunctions") // one screen: its blocks live together, as in the other homes

package com.bydmate.app.ui.home.layers

import com.bydmate.app.ui.theme.SkinState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.core.content.res.ResourcesCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.cells.coolant.CoolantViewModel
import com.bydmate.app.fork.cells.motors.MotorTempsViewModel // fork: one motor °C source
import com.bydmate.app.fork.cells.motors.denoiseMotorRpm
import com.bydmate.app.fork.range.ui.HomeRangeViewModel
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.HomeData
import com.bydmate.app.ui.home.common.LocalMockupExtra
import com.bydmate.app.ui.home.common.MockupFrame
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.home.common.TempKind
import com.bydmate.app.ui.home.common.tempGradeColor
import com.bydmate.app.ui.graphite.GrPalette
import com.bydmate.app.ui.graphite.isLight
import com.bydmate.bricks.tankApproxMark
import com.bydmate.bricks.tankToFull
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The «Слои» home (owner, 2026-11-29): the blade-series mockup «выдвинутое лезвие + бак слоями»
 * (docs/superpowers/mockups/…-gallery-blade2.html, variant 3) as a home screen. Numbers on top,
 * the Blade pack and the sliced tank below, each with a floating board (charge % / tank %), motors
 * on the right; the app's bottom bar stays under it, as with Graphite. No day chart (owner, 2026-11-30).
 */

/** Design height: the car's 1208 px content area less the app's bottom bar (as Graphite). */
private const val DESIGN_H = 1080

/** The 3D scenes are drawn in the mockup's 1280 x 720 units, this much larger. */
private const val SCENE_SCALE = 1.6f

/** The tank is taller than the pack: a smaller scale keeps its board clear of the fuel numbers above. */
private const val TANK_SCALE = 1.4f
private const val FLOOR_Y = 950f
private const val BATTERY_X = 650f

/** The pack sits this much above the floor line (owner, 2026-11-30: «приподнять»). */
private const val BATTERY_LIFT = 50f
private const val TANK_X = 1530f
private const val ENGINE_MAX_RPM = 6000
private const val MOTOR_MAX_RPM = 16000

/**
 * Where everything sits: [NORMAL] is the theme (and a tall brick); [COMPACT] a short page of «Моя панель» (owner
 * 2026-12-09: no side bars at 2560×1208) — the same blocks, tighter on top, the 3D pack and tank smaller and lower,
 * the engines denser.
 */
@Suppress("LongParameterList") // one geometry: the design height, the floor, two scales and four block tops
private class LayersGeom(
    val designH: Int, val floorY: Float, val sceneScale: Float, val tankScale: Float,
    val totalTop: Int, val energyTop: Int, val climateTop: Int, val enginesTop: Int, val dense: Boolean,
)

private val NORMAL = LayersGeom(DESIGN_H, FLOOR_Y, SCENE_SCALE, TANK_SCALE, 56, 74, 70, 360, dense = false)
private val COMPACT = LayersGeom(COMPACT_H, 755f, 1.2f, 0.95f, 36, 46, 46, 262, dense = true)

/** The compact design height: a 12×6 page at 2560×1208 is about 2512×800. */
internal const val COMPACT_H = 820

/** A page this flat (height / width) takes [COMPACT]: halfway between the two designs' shapes. */
internal const val COMPACT_SHAPE = (DESIGN_H + COMPACT_H) / 2f / 2560f

/** Whether a [w]×[h] area takes the compact layout. */
internal fun layersCompact(w: Float, h: Float): Boolean = w > 0f && h / w < COMPACT_SHAPE

/** Redraws of the 3D scenes: ~40 fps is smooth enough for slow motion and spares the head unit. */
private const val FRAME_PAUSE_MS = 16L

/* The colours follow the app's colour scheme (owner, 2026-12-09; SkinState.grPalette); snapshot state, so a new scheme redraws live. */
private val Pal: GrPalette get() = SkinState.grPalette
private val Bg: Color get() = Pal.bg
private val Label: Color get() = Pal.textTertiary
private val Soft: Color get() = Pal.textSecondary
private val Teal: Color get() = Pal.electric
private val TealBar: Color get() = Pal.electric
private val Amber: Color get() = Pal.fuel
private val Ink: Color get() = Pal.textPrimary

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int): FontFamily = FontFamily(
    listOf(200, 300, 500, 600, 700, 800).map { w ->
        Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val Manrope: FontFamily by lazy { variable(R.font.skin_manrope) }

private fun st(size: Float, weight: Int, color: Color, family: FontFamily = Manrope, spacing: Float = 0f) = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight(weight),
    fontSize = fs(size),
    lineHeight = fs(size * 1.12f),
    letterSpacing = fs(spacing),
    color = color,
    fontFeatureSettings = "tnum",
)

/** The big total: the mockup's chrome gradient; on a light scheme the same gleam in dark metal (2026-12-11). */
private val Chrome: Brush get() = if (Pal.isLight) ChromeOnLight else ChromeOnDark

private val ChromeOnDark = Brush.verticalGradient(
    0f to Color(0xFFFFFFFF), 0.36f to Color(0xFFDFE3EA), 0.49f to Color(0xFF6B7486),
    0.53f to Color(0xFFF4F6F9), 0.74f to Color(0xFFA3ABB9), 1f to Color(0xFFEEF0F4),
)

private val ChromeOnLight = Brush.verticalGradient(
    0f to Color(0xFF2A3340), 0.36f to Color(0xFF3E4756), 0.49f to Color(0xFF8A93A3),
    0.53f to Color(0xFF1E2530), 0.74f to Color(0xFF4C5565), 1f to Color(0xFF2A3340),
)

@Composable
fun LayersHome(
    data: HomeData,
    compact: Boolean = false,
    motorsVm: MotorTempsViewModel = hiltViewModel(), // fork: one motor °C source
    coolantVm: CoolantViewModel = hiltViewModel(),
    rng: HomeRangeViewModel = hiltViewModel(), // the one honest-range source every fork home shares
) {
    val tankL by rng.tankL.collectAsStateWithLifecycle()
    val tankCurve by rng.tankCurve.collectAsStateWithLifecycle()
    val motorTemps by motorsVm.temps.collectAsStateWithLifecycle()
    val coolant by coolantVm.tempC.collectAsStateWithLifecycle()
    val live by TrackingService.lastData.collectAsStateWithLifecycle()

    val hasFuel = data.fuelPercent != null
    val litreUnit = stringResource(R.string.fork_layers_litre)

    // the pack lights cell by cell as the charge steps; the fuel flows smoothly to its level
    val fuel = animateFloatAsState((data.fuelPercent ?: 0).toFloat(), tween(1600), label = "fuel")
    val time = rememberSceneTime()
    val ctx = LocalContext.current
    val pal = SkinState.grPalette
    val fonts = remember(pal) {
        SceneFonts(
            runCatching { ResourcesCompat.getFont(ctx, R.font.skin_exo2) }.getOrNull(),
            runCatching { ResourcesCompat.getFont(ctx, R.font.skin_manrope) }.getOrNull(),
            SceneColors(pal.electric, pal.fuel, pal.textTertiary),
        )
    }
    val battery = BatteryLook(
        frac = (data.socPercent ?: 0) / 100f,
        value = data.socPercent?.let { "$it %" } ?: "—",
        sub = stringResource(R.string.fork_layers_board_charge).uppercase(),
    )
    val tankScale = remember(tankL, litreUnit, tankCurve) { LayersModel.tankScale(tankL, litreUnit, tankCurve) }
    val tankSub = stringResource(R.string.fork_layers_board_tank).uppercase()

    val g = if (compact) COMPACT else NORMAL
    MockupFrame(designH = g.designH, letterbox = Bg, fillHeight = true) {
        val extra = LocalMockupExtra.current
        val floorY = g.floorY + extra * .5f
        Box(Modifier.fillMaxSize().drawBehind { backdrop(floorY) }) {
            Canvas(Modifier.fillMaxSize()) {
                val t = time.value
                val u = size.width / 2560f
                scale(u, u, pivot = Offset.Zero) {
                    translate(BATTERY_X - 300f * g.sceneScale, floorY - BATTERY_LIFT - 478f * g.sceneScale) {
                        scale(g.sceneScale, g.sceneScale, pivot = Offset.Zero) { drawBattery(t, battery, fonts) }
                    }
                    if (hasFuel) {
                        val pct = fuel.value
                        val look = TankLook(frac = pct / 100f, scale = tankScale, value = "${pct.roundToInt()} %", sub = tankSub)
                        translate(TANK_X - 880f * g.tankScale, floorY - 528f * g.tankScale) {
                            scale(g.tankScale, g.tankScale, pivot = Offset.Zero) { drawTank(t, look, fonts, BOARD_K * g.sceneScale / g.tankScale) }
                        }
                    }
                }
            }
            TotalBlock(data.forecastTotalRangeKm ?: data.totalRangeKm, data.totalRangeKm, Modifier.offset(px(80), px(g.totalTop)))
            EnergyBlock(
                caption = stringResource(R.string.fork_layers_battery), color = Teal,
                km = data.forecastEvRangeKm ?: data.evRangeKm, carKm = data.evRangeKm,
                lines = listOf(
                    stringResource(R.string.fork_layers_charge, data.socPercent?.let { "$it %" } ?: "—"),
                    stringResource(R.string.fork_layers_kwh_line, LayersModel.dec1(data.heldKwh), LayersModel.dec1(data.toFullKwh)),
                ),
                modifier = Modifier.offset(px(760), px(g.energyTop)),
            )
            if (hasFuel) {
                val litres = LayersModel.litres(data.fuelPercent, tankL, tankCurve)
                // «≈» while the tank curve is not confident at this level (or there is none yet)
                val approx = data.fuelPercent?.let { tankApproxMark(it, tankL, tankCurve) }.orEmpty()
                EnergyBlock(
                    caption = stringResource(R.string.fork_layers_fuel), color = Amber,
                    km = data.forecastFuelRangeKm ?: data.fuelRangeKm, carKm = data.fuelRangeKm,
                    lines = listOfNotNull(
                        stringResource(R.string.fork_layers_tank_pct, "${data.fuelPercent} %"),
                        litres?.let {
                            stringResource(
                                R.string.fork_layers_litres_line,
                                approx + LayersModel.dec1(it), approx + LayersModel.dec1(tankToFull(data.fuelPercent, tankL, tankCurve)),
                            )
                        },
                    ),
                    modifier = Modifier.offset(px(1290), px(g.energyTop)),
                )
            }
            ClimateBlock(data, Modifier.align(Alignment.TopEnd).padding(top = px(g.climateTop), end = px(80)))
            // fork: the one source picks the car's own fids (Leopard 5: frame 0x4DA)
            val temps = MotorTempsView(motorTemps.motorFront, motorTemps.inverterFront, motorTemps.motorRear, motorTemps.inverterRear)
            EnginesBlock(
                engineRpm = data.engineRpm?.let(::abs).takeIf { hasFuel || it != null },
                coolant = coolant,
                frontRpm = denoiseMotorRpm(live?.motorRpmFront),
                rearRpm = denoiseMotorRpm(live?.motorRpmRear),
                temps = temps,
                modifier = Modifier.offset(px(1980), px(g.enginesTop + extra * .4f)).width(px(500)),
                dense = g.dense,
            )
        }
    }
}

/** Seconds since the home came up, advanced every frame while it is started; read only while drawing. */
@Composable
private fun rememberSceneTime(): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val start = androidx.compose.runtime.withFrameNanos { it } - (t.floatValue * 1e9f).toLong()
            while (true) {
                androidx.compose.runtime.withFrameNanos { n -> t.floatValue = (n - start) / 1e9f }
                delay(FRAME_PAUSE_MS)
            }
        }
    }
    return t
}

/** The mockup's backdrop: dark, a teal glow behind the pack, an amber one behind the tank, a glossy floor. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.backdrop(floorY: Float) {
    val u = size.width / 2560f
    drawRect(Bg)
    drawRect(
        Brush.verticalGradient(listOf(lerp(Bg, Color.White, .02f), Bg), startY = (floorY - 30) * u, endY = size.height),
        topLeft = Offset(0f, (floorY - 30) * u),
        size = Size(size.width, size.height - (floorY - 30) * u),
    )
    scale(u, u, pivot = Offset.Zero) {
        glow(BATTERY_X, floorY - 120, 900f, 480f, TealBar.copy(alpha = .09f))
        glow(TANK_X, floorY - 140, 700f, 480f, Amber.copy(alpha = .08f))
    }
}

@Composable
private fun TotalBlock(km: Int?, carKm: Int?, modifier: Modifier) {
    Column(modifier) {
        Text(stringResource(R.string.fork_layers_range_forecast).uppercase(), style = st(23f, 600, Label, spacing = 4.8f))
        Text(
            km?.toString() ?: "—", maxLines = 1, softWrap = false,
            style = st(210f, 800, Ink, spacing = -9f).copy(brush = Chrome, lineHeight = fs(200f)),
            modifier = Modifier.padding(top = px(14)),
        )
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.fork_layers_range_car))
                append(" ")
                withStyle(SpanStyle(color = Ink, fontWeight = FontWeight(600))) { append(carKm?.toString() ?: "—") }
            },
            style = st(28f, 500, Label), modifier = Modifier.padding(top = px(12)),
        )
    }
}

/** ВВБ and fuel share one font and one grid, so their numbers and lines sit level (owner, 2026-11-30). */
@Composable
private fun EnergyBlock(caption: String, color: Color, km: Int?, carKm: Int?, lines: List<String>, modifier: Modifier) {
    val unit = stringResource(R.string.fork_layers_km)
    Column(modifier) {
        Text(caption.uppercase(), style = st(25f, 600, color, spacing = 5f))
        Row(Modifier.padding(top = px(10))) {
            Text(
                km?.toString() ?: "—", maxLines = 1, softWrap = false, style = st(116f, 300, Ink, spacing = -2f),
                modifier = Modifier.alignByBaseline(),
            )
            Text(unit, style = st(34f, 500, Label), modifier = Modifier.padding(start = px(12)).alignByBaseline())
        }
        Text(
            stringResource(R.string.fork_layers_car_km, carKm?.toString() ?: "—"),
            style = st(26f, 500, Label), modifier = Modifier.padding(top = px(8)),
        )
        lines.forEach { Text(it, style = st(26f, 500, Soft), modifier = Modifier.padding(top = px(6))) }
    }
}

@Composable
private fun ClimateBlock(data: HomeData, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Row(horizontalArrangement = Arrangement.spacedBy(px(40))) {
            Temp(data.outsideTemp, TempKind.OUTSIDE, stringResource(R.string.fork_layers_outside))
            TempDivider()
            Temp(data.insideTemp, TempKind.CABIN, stringResource(R.string.fork_layers_inside))
            TempDivider()
            Temp(data.batteryTemp, TempKind.BATTERY, stringResource(R.string.fork_layers_battery))
        }
        Text(
            stringResource(
                R.string.fork_layers_soh_12v,
                data.sohPercent?.let { "${it.roundToInt()} %" } ?: "—",
                LayersModel.dec1(data.voltage12v),
            ),
            style = st(25f, 500, Soft), modifier = Modifier.padding(top = px(26)),
        )
    }
}

/** A barely visible line between two temperatures (owner, 2026-11-30). */
@Composable
private fun TempDivider() {
    Box(Modifier.padding(top = px(14)).width(px(2)).height(px(112)).background(Label.copy(alpha = .22f)))
}

@Composable
private fun Temp(c: Int?, kind: TempKind, caption: String) {
    // the caption starts where the number does (owner, 2026-11-30); the number is coloured by its health grade
    Column(horizontalAlignment = Alignment.Start) {
        Text(c?.let { "${it.toString().replace('-', '−')}°" } ?: "—", maxLines = 1, style = st(84f, 300, tempGradeColor(kind, c) ?: Ink))
        Text(caption.uppercase(), style = st(21f, 600, Label, spacing = 4f), modifier = Modifier.padding(top = px(6)))
    }
}

/** Motor and inverter °C, front and rear. */
private class MotorTempsView(val motorFront: Int?, val invFront: Int?, val motorRear: Int?, val invRear: Int?)

private fun Int?.deg(): String = this?.let { "$it°" } ?: "—"

@Composable
private fun EnginesBlock(
    engineRpm: Int?,
    coolant: Int?,
    frontRpm: Int?,
    rearRpm: Int?,
    temps: MotorTempsView,
    modifier: Modifier,
    dense: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(px(if (dense) 14 else 28))) {
        Text(stringResource(R.string.fork_layers_engines).uppercase(), style = st(22f, 600, Label, spacing = 4.4f))
        if (engineRpm != null) {
            EngineRow(
                stringResource(R.string.fork_layers_ice), engineRpm, ENGINE_MAX_RPM, Amber,
                listOf(stringResource(R.string.fork_layers_coolant, coolant.deg())), dense,
            )
        }
        EngineRow(
            stringResource(R.string.fork_layers_front), frontRpm, MOTOR_MAX_RPM, TealBar,
            listOf(
                stringResource(R.string.fork_layers_motor, temps.motorFront.deg()),
                stringResource(R.string.fork_layers_inverter, temps.invFront.deg()),
            ),
            dense,
        )
        EngineRow(
            stringResource(R.string.fork_layers_rear), rearRpm, MOTOR_MAX_RPM, TealBar,
            listOf(
                stringResource(R.string.fork_layers_motor, temps.motorRear.deg()),
                stringResource(R.string.fork_layers_inverter, temps.invRear.deg()),
            ),
            dense,
        )
    }
}

@Composable
@Suppress("LongParameterList") // one row: its name, revs, scale, colour, temperatures and density
private fun EngineRow(name: String, rpm: Int?, max: Int, color: Color, temps: List<String>, dense: Boolean = false) {
    Column {
        Text(name.uppercase(), style = st(21f, 600, Label, spacing = 3.6f))
        Row(Modifier.padding(top = px(if (dense) 2 else 6))) {
            Text(LayersModel.rpm(rpm), maxLines = 1, style = st(if (dense) 46f else 60f, 300, Ink), modifier = Modifier.alignByBaseline())
            Text(
                stringResource(R.string.fork_layers_rpm), style = st(24f, 500, Label),
                modifier = Modifier.padding(start = px(10)).alignByBaseline(),
            )
        }
        val share = LayersModel.share(rpm, max)
        Box(
            // larger and brighter than at first (owner, 2026-11-30)
            Modifier.padding(top = px(if (dense) 6 else 12)).fillMaxWidth().height(px(if (dense) 9 else 11))
                .background(Ink.copy(alpha = .16f), RoundedCornerShape(px(6))),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(lerp(color, Color.White, .18f), RoundedCornerShape(px(6))))
        }
        Row(Modifier.padding(top = px(if (dense) 6 else 12)), horizontalArrangement = Arrangement.spacedBy(px(22))) {
            temps.forEach { Text(it, style = st(if (dense) 22f else 24f, 500, Soft)) }
        }
    }
}
