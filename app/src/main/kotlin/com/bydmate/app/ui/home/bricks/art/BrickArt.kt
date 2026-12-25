package com.bydmate.app.ui.home.bricks.art

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AirlineSeatReclineNormal
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.EvStation
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.TireRepair
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import com.bydmate.app.R
import com.bydmate.bricks.DIAL_ARC

/**
 * What a tile draws by name, not by picture: «the battery icon», «a ring at 78 %», «a dial». The tiles ask the set of
 * the look ([LocalBrickArt]); the set answers. A new set is one more [BrickArt] in [BrickArts.ALL]: it may take the
 * standard answers and change only some. fork-local.
 */
enum class ArtIcon { BATTERY, THERMOMETER, ROUTE, FUEL, GAUGE, PLUG, SPEED, WHEEL, CAR, SEAT, HEART, CLOCK }

/** A picture of a set: a drawable of the app or a vector (Material icons). */
sealed interface ArtImage {
    data class Res(@DrawableRes val id: Int) : ArtImage
    data class Vector(val image: ImageVector) : ArtImage
}

/** How a ring (the charge, a gauge) is drawn: its stroke as a share of the size, round ends, or that many segments. */
@Immutable
data class RingStyle(val strokeShare: Float = 0.12f, val roundCaps: Boolean = true, val segments: Int = 0)

/** How a bar is drawn: round ends, or that many segments. */
@Immutable
data class BarStyle(val rounded: Boolean = true, val segments: Int = 0)

@Immutable
data class BrickArt(
    val id: String,
    val icons: Map<ArtIcon, ArtImage>,
    val ring: RingStyle = RingStyle(),
    val bar: BarStyle = BarStyle(),
    /** The dial every tile with the standard dial draws (a tile's own pick of a dial still wins); null — the standard. */
    val dial: String? = null,
)

object BrickArts {
    /** Today's look: the Graphite line icons, round rings and bars, the classic dial. */
    val STANDARD = BrickArt(
        id = "standard",
        icons = mapOf(
            ArtIcon.BATTERY to ArtImage.Res(R.drawable.gr_ic_battery),
            ArtIcon.THERMOMETER to ArtImage.Res(R.drawable.gr_ic_therm),
            ArtIcon.ROUTE to ArtImage.Res(R.drawable.gr_ic_route),
            ArtIcon.FUEL to ArtImage.Res(R.drawable.gr_ic_fuel),
            ArtIcon.GAUGE to ArtImage.Res(R.drawable.gr_ic_gauge),
            ArtIcon.PLUG to ArtImage.Res(R.drawable.gr_ic_plug),
            ArtIcon.SPEED to ArtImage.Res(R.drawable.gr_ic_speed),
            ArtIcon.WHEEL to ArtImage.Res(R.drawable.gr_ic_wheel),
            ArtIcon.CAR to ArtImage.Res(R.drawable.gr_ic_car),
            ArtIcon.SEAT to ArtImage.Res(R.drawable.gr_ic_seat),
            ArtIcon.HEART to ArtImage.Res(R.drawable.gr_ic_heart),
            ArtIcon.CLOCK to ArtImage.Res(R.drawable.gr_ic_clock),
        ),
    )

    /** «Сегменты»: Material outline icons, segmented rings and bars, the arc dial. */
    val SEGMENTS = STANDARD.copy(
        id = "segments",
        icons = mapOf(
            ArtIcon.BATTERY to ArtImage.Vector(Icons.Outlined.BatteryChargingFull),
            ArtIcon.THERMOMETER to ArtImage.Vector(Icons.Outlined.Thermostat),
            ArtIcon.ROUTE to ArtImage.Vector(Icons.Outlined.Route),
            ArtIcon.FUEL to ArtImage.Vector(Icons.Outlined.LocalGasStation),
            ArtIcon.GAUGE to ArtImage.Vector(Icons.Outlined.Explore),
            ArtIcon.PLUG to ArtImage.Vector(Icons.Outlined.EvStation),
            ArtIcon.SPEED to ArtImage.Vector(Icons.Outlined.Speed),
            ArtIcon.WHEEL to ArtImage.Vector(Icons.Outlined.TireRepair),
            ArtIcon.CAR to ArtImage.Vector(Icons.Outlined.DirectionsCar),
            ArtIcon.SEAT to ArtImage.Vector(Icons.Outlined.AirlineSeatReclineNormal),
            ArtIcon.HEART to ArtImage.Vector(Icons.Outlined.FavoriteBorder),
            ArtIcon.CLOCK to ArtImage.Vector(Icons.Outlined.Schedule),
        ),
        ring = RingStyle(strokeShare = 0.14f, roundCaps = false, segments = 12),
        bar = BarStyle(rounded = false, segments = 10),
        dial = DIAL_ARC,
    )

    val ALL: List<BrickArt> = listOf(STANDARD, SEGMENTS)

    fun byId(id: String?): BrickArt = ALL.firstOrNull { it.id == id } ?: STANDARD
}

/** The set the tiles draw with; the home provides the one chosen in «Внешний вид». */
val LocalBrickArt = staticCompositionLocalOf { BrickArts.STANDARD }

/** [icon] of [art] in [tint]; an icon the set lacks comes from the standard set. */
@Composable
fun ArtIconImage(icon: ArtIcon, tint: Color, modifier: Modifier, art: BrickArt = LocalBrickArt.current) {
    when (val img = art.icons[icon] ?: BrickArts.STANDARD.icons.getValue(icon)) {
        is ArtImage.Res -> Icon(painterResource(img.id), contentDescription = null, tint = tint, modifier = modifier)
        is ArtImage.Vector -> Icon(img.image, contentDescription = null, tint = tint, modifier = modifier)
    }
}
