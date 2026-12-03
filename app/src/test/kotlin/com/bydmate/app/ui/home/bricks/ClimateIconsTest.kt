package com.bydmate.app.ui.home.bricks

import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import com.bydmate.app.R
import com.bydmate.bricks.BrickTypes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClimateIconsTest {
    @Test fun everyPathParses() = ClimateArt.allD.forEach { d ->
        val nodes = PathParser().parsePathString(d).toNodes()
        assertTrue(d, nodes.isNotEmpty() && nodes.first() is PathNode.MoveTo)
    }

    @Test fun arrowUpMatchesMockup() {
        val (shaft, head) = ClimateArt.arrowUp(11f, 41f, 17f)
        assertEquals("M11.0 41.0 q-1.4 -2.6 0 -5.2 q1.4 -2.6 0 -5.2 q-1.4 -2.6 0 -5.2 L11.0 17.0", shaft)
        assertEquals("M8.4 19.6 L11.0 17.0 L13.6 19.6", head)
    }

    @Test fun arrowLeftMatchesMockup() {
        val (shaft, head) = ClimateArt.arrowLeft(12f, 33.5f, 17f)
        assertEquals("M33.5 12.0 q-2.6 -1.4 -5.2 0 q-2.6 1.4 -5.2 0 L17.0 12.0", shaft)
        assertEquals("M19.6 9.4 L17.0 12.0 L19.6 14.6", head)
    }

    @Test fun threeArrowsEach() {
        assertEquals(3, ClimateArt.heatArrowsD.size)
        assertEquals(3, ClimateArt.ventArrowsD.size)
        assertEquals(3, ClimateArt.wheelArrowsD.size)
    }

    @Test fun catalogIconIsTheSeat() = assertEquals(R.drawable.gr_ic_seat, brickIconRes(BrickTypes.CLIMATE_KEYS, null))
}
