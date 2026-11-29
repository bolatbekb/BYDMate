package com.bydmate.app.ui.home.layers

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
import com.bydmate.app.fork.cells.motors.Leopard5MotorsViewModel
import com.bydmate.app.fork.cells.motors.denoiseMotorRpm
import com.bydmate.app.fork.range.RealRangePredictor
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.HomeData
import com.bydmate.app.ui.home.common.LocalMockupExtra
import com.bydmate.app.ui.home.common.MockupFrame
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.home.graphite.EnergySeries
import com.bydmate.app.ui.home.graphite.GraphiteViewModel
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The «Слои» home (owner, 2026-11-29): the blade-series mockup «выдвинутое лезвие + бак слоями»
 * (docs/superpowers/mockups/…-gallery-blade2.html, variant 3) as a home screen. Numbers on top,
 * the Blade pack with a lifted cell and the sliced tank in the middle, motors on the right, the
 * day chart at the bottom; the app's bottom bar stays under it, as with Graphite.
 */

/** Design height: the car's 1208 px content area less the app's bottom bar (as Graphite). */
private const val DESIGN_H = 1080

/** The 3D scenes are drawn in the mockup's 1280 x 720 units, this much larger. */
private const val SCENE_SCALE = 1.3f
private const val FLOOR_Y = 740f
private const val BATTERY_X = 620f
private const val TANK_X = 1440f
private const val ENGINE_MAX_RPM = 6000
private const val MOTOR_MAX_RPM = 16000

/** Redraws of the 3D scenes: ~40 fps is smooth enough for slow motion and spares the head unit. */
private const val FRAME_PAUSE_MS = 16L

private val Bg = Color(0xFF07080B)
private val Label = Color(0xFF7A8594)
private val Soft = Color(0xFFAAB3C0)
private val Teal = Color(0xFF4FE3C6)
private val TealBar = Color(0xFF32D9B8)
private val Amber = Color(0xFFF2B35B)
private val Ink = Color(0xFFF4F6F9)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int): FontFamily = FontFamily(
    listOf(200, 300, 500, 600, 700, 800).map { w ->
        Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val Manrope: FontFamily by lazy { variable(R.font.skin_manrope) }
private val Exo: FontFamily by lazy { variable(R.font.skin_exo2) }

private fun st(size: Float, weight: Int, color: Color, family: FontFamily = Manrope, spacing: Float = 0f) = TextStyle(
    fontFamily = family,
    fontWeight = FontWeight(weight),
    fontSize = fs(size),
    lineHeight = fs(size * 1.12f),
    letterSpacing = fs(spacing),
    color = color,
    fontFeatureSettings = "tnum",
)

/** The big total: the mockup's chrome gradient. */
private val Chrome = Brush.verticalGradient(
    0f to Color(0xFFFFFFFF), 0.36f to Color(0xFFDFE3EA), 0.49f to Color(0xFF6B7486),
    0.53f to Color(0xFFF4F6F9), 0.74f to Color(0xFFA3ABB9), 1f to Color(0xFFEEF0F4),
)

@Composable
fun LayersHome(
    data: HomeData,
    gvm: GraphiteViewModel = hiltViewModel(),
    vm: LayersViewModel = hiltViewModel(),
    motorsVm: Leopard5MotorsViewModel = hiltViewModel(),
    coolantVm: CoolantViewModel = hiltViewModel(),
) {
    val soh by gvm.sohPercent.collectAsStateWithLifecycle()
    val tankL by gvm.tankCapacityL.collectAsStateWithLifecycle()
    val capacitySet by gvm.batteryCapacityKwh.collectAsStateWithLifecycle()
    val consumption by gvm.consumption.collectAsStateWithLifecycle()
    val reserve by gvm.batteryReservePct.collectAsStateWithLifecycle()
    val day by vm.day.collectAsStateWithLifecycle()
    val l5 by motorsVm.active.collectAsStateWithLifecycle()
    val l5Temps by motorsVm.temps.collectAsStateWithLifecycle()
    val coolant by coolantVm.tempC.collectAsStateWithLifecycle()
    val live by TrackingService.lastData.collectAsStateWithLifecycle()

    val capacity = capacitySet ?: data.liveCapacityKwh
    val real = remember(consumption, data.socPercent, data.fuelPercent, capacity, tankL, data.evRangeKm, data.fuelRangeKm, reserve) {
        RealRangePredictor.compute(
            consumption, data.socPercent, data.fuelPercent, capacity, tankL, data.evRangeKm, data.fuelRangeKm, reserve,
        )
    }
    val held = LayersModel.kwhHeld(live?.batteryRemainKwh, data.socPercent, capacity)
    val toFull = LayersModel.toFull(held, capacity)
    val hasFuel = data.fuelPercent != null
    val litreUnit = stringResource(R.string.fork_layers_litre)

    // the pack lights cell by cell as the charge steps; the fuel flows smoothly to its level
    val fuel = animateFloatAsState((data.fuelPercent ?: 0).toFloat(), tween(1600), label = "fuel")
    val time = rememberSceneTime()
    val ctx = LocalContext.current
    val fonts = remember {
        SceneFonts(
            runCatching { ResourcesCompat.getFont(ctx, R.font.skin_exo2) }.getOrNull(),
            runCatching { ResourcesCompat.getFont(ctx, R.font.skin_manrope) }.getOrNull(),
        )
    }
    val battery = BatteryLook(
        frac = (data.socPercent ?: 0) / 100f,
        value = LayersModel.dec1(held),
        sub = stringResource(R.string.fork_layers_cell_sub, LayersModel.dec1(toFull)),
    )
    val tankScale = remember(tankL, litreUnit) { LayersModel.tankScale(tankL, litreUnit) }
    val freeCaption = stringResource(R.string.fork_layers_free).uppercase()
    val heldCaption = stringResource(R.string.fork_layers_in_tank).uppercase()

    MockupFrame(designH = DESIGN_H, letterbox = Bg, fillHeight = true) {
        val extra = LocalMockupExtra.current
        val floorY = FLOOR_Y + extra * .5f
        Box(Modifier.fillMaxSize().drawBehind { backdrop(floorY) }) {
            Canvas(Modifier.fillMaxSize()) {
                val t = time.value
                val u = size.width / 2560f
                scale(u, u, pivot = Offset.Zero) {
                    translate(BATTERY_X - 300f * SCENE_SCALE, floorY - 478f * SCENE_SCALE) {
                        scale(SCENE_SCALE, SCENE_SCALE, pivot = Offset.Zero) { drawBattery(t, battery, fonts) }
                    }
                    if (hasFuel) {
                        val pct = fuel.value
                        val l = LayersModel.litres(pct, tankL)
                        val look = TankLook(
                            frac = pct / 100f,
                            scale = tankScale,
                            free = l?.let { "${LayersModel.dec1(tankL!! - it)} $litreUnit" } ?: "${(100 - pct).roundToInt()} %",
                            held = l?.let { "${LayersModel.dec1(it)} $litreUnit" } ?: "${pct.roundToInt()} %",
                            freeCaption = freeCaption,
                            heldCaption = heldCaption,
                        )
                        translate(TANK_X - 880f * SCENE_SCALE, floorY - 528f * SCENE_SCALE) {
                            scale(SCENE_SCALE, SCENE_SCALE, pivot = Offset.Zero) { drawTank(t, look, fonts) }
                        }
                    }
                }
            }
            TotalBlock(real.totalKm ?: data.totalRangeKm, data.totalRangeKm, Modifier.offset(px(80), px(56)))
            EnergyBlock(
                caption = stringResource(R.string.fork_layers_battery), color = Teal, family = Exo,
                km = real.evKm ?: data.evRangeKm, carKm = data.evRangeKm,
                line = stringResource(
                    R.string.fork_layers_charge, data.socPercent?.let { "$it %" } ?: "—", LayersModel.dec1(held),
                ),
                modifier = Modifier.offset(px(760), px(74)),
            )
            if (hasFuel) {
                val litres = LayersModel.litres(data.fuelPercent?.toFloat(), tankL)
                EnergyBlock(
                    caption = stringResource(R.string.fork_layers_fuel), color = Amber, family = Manrope,
                    km = real.fuelKm ?: data.fuelRangeKm, carKm = data.fuelRangeKm,
                    line = if (litres != null) {
                        stringResource(R.string.fork_layers_tank, "${data.fuelPercent} %", LayersModel.dec1(litres))
                    } else {
                        stringResource(R.string.fork_layers_tank_pct, "${data.fuelPercent} %")
                    },
                    modifier = Modifier.offset(px(1290), px(74)),
                )
            }
            ClimateBlock(data, soh, Modifier.align(Alignment.TopEnd).padding(top = px(70), end = px(80)))
            val temps = if (l5) {
                MotorTempsView(l5Temps?.motorFront, l5Temps?.inverterFront, l5Temps?.motorRear, l5Temps?.inverterRear)
            } else {
                MotorTempsView(live?.motorTempFront, live?.inverterTempFront, live?.motorTempRear, live?.inverterTempRear)
            }
            EnginesBlock(
                engineRpm = data.engineRpm?.let(::abs).takeIf { hasFuel || it != null },
                coolant = coolant,
                frontRpm = denoiseMotorRpm(live?.motorRpmFront),
                rearRpm = denoiseMotorRpm(live?.motorRpmRear),
                temps = temps,
                modifier = Modifier.offset(px(1980), px(410 + extra * .4f)).width(px(500)),
            )
            DayBlock(
                day, litreUnit,
                Modifier.align(Alignment.BottomStart).padding(start = px(80), bottom = px(34)).width(px(1800)),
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
        Brush.verticalGradient(listOf(Color(0xFF0A0C10), Bg), startY = (floorY - 30) * u, endY = size.height),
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
                withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight(600))) { append(carKm?.toString() ?: "—") }
            },
            style = st(28f, 500, Label), modifier = Modifier.padding(top = px(12)),
        )
    }
}

@Composable
private fun EnergyBlock(caption: String, color: Color, family: FontFamily, km: Int?, carKm: Int?, line: String, modifier: Modifier) {
    val unit = stringResource(R.string.fork_layers_km)
    Column(modifier) {
        Text(caption.uppercase(), style = st(25f, 600, color, family, spacing = 5f))
        Row(Modifier.padding(top = px(10))) {
            Text(
                km?.toString() ?: "—", maxLines = 1, softWrap = false, style = st(116f, 300, Color.White, family, spacing = -2f),
                modifier = Modifier.alignByBaseline(),
            )
            Text(unit, style = st(34f, 500, Label), modifier = Modifier.padding(start = px(12)).alignByBaseline())
        }
        Text(
            stringResource(R.string.fork_layers_car_km, carKm?.toString() ?: "—"),
            style = st(26f, 500, Label), modifier = Modifier.padding(top = px(8)),
        )
        Text(line, style = st(26f, 500, Soft), modifier = Modifier.padding(top = px(6)))
    }
}

@Composable
private fun ClimateBlock(data: HomeData, soh: Float?, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Row(horizontalArrangement = Arrangement.spacedBy(px(56))) {
            Temp(data.outsideTemp, stringResource(R.string.fork_layers_outside))
            Temp(data.insideTemp, stringResource(R.string.fork_layers_inside))
            Temp(data.batteryTemp, stringResource(R.string.fork_layers_battery))
        }
        Text(
            stringResource(
                R.string.fork_layers_soh_12v,
                soh?.let { "${it.roundToInt()} %" } ?: "—",
                LayersModel.dec1(data.voltage12v),
            ),
            style = st(25f, 500, Soft), modifier = Modifier.padding(top = px(26)),
        )
    }
}

@Composable
private fun Temp(c: Int?, caption: String) {
    Column(horizontalAlignment = Alignment.End) {
        Text(c?.let { "${it.toString().replace('-', '−')}°" } ?: "—", maxLines = 1, style = st(84f, 300, Color.White))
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
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(px(34))) {
        Text(stringResource(R.string.fork_layers_engines).uppercase(), style = st(22f, 600, Label, spacing = 4.4f))
        if (engineRpm != null) {
            EngineRow(
                stringResource(R.string.fork_layers_ice), engineRpm, ENGINE_MAX_RPM, Amber,
                listOf(stringResource(R.string.fork_layers_coolant, coolant.deg())),
            )
        }
        EngineRow(
            stringResource(R.string.fork_layers_front), frontRpm, MOTOR_MAX_RPM, TealBar,
            listOf(
                stringResource(R.string.fork_layers_motor, temps.motorFront.deg()),
                stringResource(R.string.fork_layers_inverter, temps.invFront.deg()),
            ),
        )
        EngineRow(
            stringResource(R.string.fork_layers_rear), rearRpm, MOTOR_MAX_RPM, TealBar,
            listOf(
                stringResource(R.string.fork_layers_motor, temps.motorRear.deg()),
                stringResource(R.string.fork_layers_inverter, temps.invRear.deg()),
            ),
        )
    }
}

@Composable
private fun EngineRow(name: String, rpm: Int?, max: Int, color: Color, temps: List<String>) {
    Column {
        Text(name.uppercase(), style = st(21f, 600, Label, spacing = 3.6f))
        Row(Modifier.padding(top = px(6))) {
            Text(LayersModel.rpm(rpm), maxLines = 1, style = st(60f, 300, Color.White), modifier = Modifier.alignByBaseline())
            Text(
                stringResource(R.string.fork_layers_rpm), style = st(24f, 500, Label),
                modifier = Modifier.padding(start = px(10)).alignByBaseline(),
            )
        }
        val share = LayersModel.share(rpm, max)
        Box(
            Modifier.padding(top = px(12)).fillMaxWidth().height(px(6))
                .background(Color.White.copy(alpha = .1f), RoundedCornerShape(px(3))),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share).background(color, RoundedCornerShape(px(3))))
        }
        Row(Modifier.padding(top = px(12)), horizontalArrangement = Arrangement.spacedBy(px(22))) {
            temps.forEach { Text(it, style = st(24f, 500, Soft)) }
        }
    }
}

/** «За день»: today's kWh (teal) and litres (amber) in two-hour buckets; the dashed line is now. */
@Composable
private fun DayBlock(day: EnergySeries?, litreUnit: String, modifier: Modifier) {
    val kwhUnit = stringResource(R.string.fork_layers_kwh)
    val kmUnit = stringResource(R.string.fork_layers_km)
    Column(modifier) {
        Text(
            buildAnnotatedString {
                append(stringResource(R.string.fork_layers_day).uppercase())
                append("  ·  ")
                withStyle(SpanStyle(color = Color.White, letterSpacing = fs(0.8f))) {
                    append(daySummary(day, kwhUnit, litreUnit, kmUnit))
                }
            },
            style = st(23f, 600, Label, spacing = 4.6f),
        )
        Spacer(Modifier.height(px(18)))
        DayBars(day, Modifier.fillMaxWidth().height(px(96)))
        Row(Modifier.fillMaxWidth().padding(top = px(10))) {
            val labels = day?.labels ?: List(12) { "%02d".format(it * 2) }
            labels.forEachIndexed { i, l ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (i % 2 == 0) Text("${l.trimStart('0').ifEmpty { "0" }}:00", style = st(21f, 500, Color(0xFF6F7D8C)))
                }
            }
        }
    }
}

private fun daySummary(day: EnergySeries?, kwh: String, l: String, km: String): String {
    if (day == null || day.empty) return "—"
    return buildList {
        add("${LayersModel.dec1(day.totalKwh)} $kwh")
        day.totalLitres?.let { add("${LayersModel.dec1(it)} $l") }
        day.kwhPer100?.let { add("${LayersModel.dec1(it)}/100") }
        add("${day.totalKm.roundToInt()} $km")
    }.joinToString(" · ")
}

@Composable
private fun DayBars(day: EnergySeries?, modifier: Modifier) {
    val now = remember { LocalTime.now() }
    Canvas(modifier) {
        val n = day?.kwh?.size ?: 12
        val bw = size.width / n
        val g = bw * .26f
        val w = bw - g
        val h = size.height
        val kwh = day?.kwh.orEmpty()
        val lit = day?.litres.orEmpty()
        val max = maxOf(kwh.maxOrNull() ?: 0.0, lit.maxOrNull() ?: 0.0, 0.5)
        val current = day?.current ?: (now.hour / 2)
        val energy = Brush.verticalGradient(listOf(Color(0xFF9CF7E4), Color(0xFF32D9B8), Color(0xFF0F6B5B)))
        val fuel = Brush.verticalGradient(listOf(Color(0xFFFFD18A), Color(0xFFE8932F)))
        for (i in 0 until n) {
            val x = i * bw + g / 2
            val v = kwh.getOrNull(i) ?: 0.0
            val f = lit.getOrNull(i) ?: 0.0
            if (i > current || (v <= 0.0 && f <= 0.0)) {
                drawRoundRect(
                    if (i > current) Color(0xFF13171C) else Color(0xFF222930),
                    Offset(x, h - 6), Size(w, 6f), CornerRadius(3f),
                )
                continue
            }
            val bh = (v / max * (h - 10)).toFloat()
            val fh = (f / max * (h - 10)).toFloat()
            if (bh > 0f) {
                val ch = minOf(w * .5f, bh * .4f)
                val path = Path().apply {
                    moveTo(x, h); lineTo(x, h - bh + ch); lineTo(x + w, h - bh); lineTo(x + w, h); close()
                }
                drawPath(path, energy)
            }
            if (fh > 0f) {
                drawRoundRect(fuel, Offset(x, h - bh - fh - 6), Size(w, fh), CornerRadius(minOf(w, fh) / 2))
            }
        }
        val nx = ((now.hour + now.minute / 60f) / 24f) * size.width
        drawLine(
            Color.White.copy(alpha = .7f), Offset(nx, 0f), Offset(nx, h), strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
        )
        drawCircle(Color.White, 7f, Offset(nx, 0f))
    }
}
