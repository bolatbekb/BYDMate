package com.bydmate.app.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDataGateTest {
    @Test fun gate() {
        assertFalse(buildsHomeData(HomeStyle.BRICKS)); assertFalse(buildsHomeData(HomeStyle.STANDARD))
        listOf(HomeStyle.KENWOOD, HomeStyle.ONKYO, HomeStyle.CDRIVE, HomeStyle.GRAPHITE, HomeStyle.LAYERS)
            .forEach { assertTrue(it.id, buildsHomeData(it)) }
    }
}
