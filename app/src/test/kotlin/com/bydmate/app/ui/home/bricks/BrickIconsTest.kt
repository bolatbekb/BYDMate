package com.bydmate.app.ui.home.bricks

import com.bydmate.app.ui.home.bricks.art.ArtIcon
import com.bydmate.app.ui.home.bricks.art.ArtImage
import com.bydmate.app.ui.home.bricks.art.BrickArts
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricGroup
import com.bydmate.bricks.Metrics
import com.bydmate.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The standard set's drawable for a tile's icon. */
internal fun brickIconRes(typeId: String, metric: MetricDef?): Int =
    (BrickArts.STANDARD.icons.getValue(brickIcon(typeId, metric)) as ArtImage.Res).id

class BrickIconsTest {
    @Test fun everySetHasEveryIcon() = BrickArts.ALL.forEach { art ->
        assertEquals(art.id, ArtIcon.entries.toSet(), art.icons.keys)
    }

    @Test fun everyGroupTypeAndMetricGroupHasAnIcon() {
        listOf("battery", "climate", "trip", "phev").forEach { assertNotEquals(it, 0, brickIconRes(it, null)) }
        MetricGroup.entries.forEach { g ->
            Metrics.ALL.firstOrNull { it.group == g }?.let { assertNotEquals(g.name, 0, brickIconRes("single", it)) }
        }
    }

    @Test fun newTypesIcons() {
        mapOf(
            "range" to R.drawable.gr_ic_gauge, "charging" to R.drawable.gr_ic_plug, "drive" to R.drawable.gr_ic_speed,
            "tyres" to R.drawable.gr_ic_wheel, "body" to R.drawable.gr_ic_car, "cabin" to R.drawable.gr_ic_seat,
            "health" to R.drawable.gr_ic_heart, "period" to R.drawable.gr_ic_clock, "navigator" to R.drawable.gr_ic_route,
            "photos" to R.drawable.gr_ic_car,
            "speedo" to R.drawable.gr_ic_speed, "motors" to R.drawable.gr_ic_speed, "engine" to R.drawable.gr_ic_fuel,
        ).forEach { (type, icon) -> assertEquals(type, icon, brickIconRes(type, null)) }
    }
}
