package com.bydmate.app.ui.home.bricks

import com.bydmate.bricks.MetricGroup
import com.bydmate.bricks.Metrics
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BrickIconsTest {
    @Test fun everyGroupTypeAndMetricGroupHasAnIcon() {
        listOf("battery", "climate", "trip", "phev").forEach { assertNotEquals(it, 0, brickIconRes(it, null)) }
        MetricGroup.entries.forEach { g ->
            Metrics.ALL.firstOrNull { it.group == g }?.let { assertNotEquals(g.name, 0, brickIconRes("single", it)) }
        }
    }
}
