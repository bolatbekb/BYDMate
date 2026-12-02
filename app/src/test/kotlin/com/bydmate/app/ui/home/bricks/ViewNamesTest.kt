package com.bydmate.app.ui.home.bricks

import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.edit.metricGroupRes
import com.bydmate.app.ui.home.bricks.edit.viewNameRes
import com.bydmate.bricks.MetricGroup
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.VIEW_NUMBER
import com.bydmate.bricks.VIEW_TACHO
import com.bydmate.bricks.singleViews
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ViewNamesTest {
    @Test fun everyViewHasItsName() {
        for (def in Metrics.ALL) {
            for (v in singleViews(def)) {
                if (v == VIEW_NUMBER) {
                    assertEquals(v, R.string.bricks_view_number, viewNameRes(v))
                } else {
                    assertNotEquals("${def.key}/$v", R.string.bricks_view_number, viewNameRes(v))
                }
            }
        }
    }

    @Test fun tachoName() {
        assertEquals(R.string.bricks_view_tacho, viewNameRes(VIEW_TACHO))
    }

    @Test fun unknownViewIsNumber() {
        assertEquals(R.string.bricks_view_number, viewNameRes("zzz"))
    }

    @Test fun groupNames() {
        assertEquals(R.string.bricks_title_battery, metricGroupRes(MetricGroup.BATTERY))
        assertEquals(R.string.bricks_title_climate, metricGroupRes(MetricGroup.CLIMATE))
        assertEquals(R.string.bricks_title_trip, metricGroupRes(MetricGroup.TRIP))
        assertEquals(R.string.bricks_group_drive, metricGroupRes(MetricGroup.DRIVE))
        assertEquals(R.string.bricks_title_phev, metricGroupRes(MetricGroup.PHEV))
        assertEquals(R.string.bricks_title_tyres, metricGroupRes(MetricGroup.TYRES))
        MetricGroup.entries.forEach { assertNotEquals(it.name, R.string.bricks_label_unknown, metricGroupRes(it)) }
    }
}
