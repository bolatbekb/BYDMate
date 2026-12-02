package com.bydmate.app.ui.home.bricks.wx

import com.bydmate.bricks.WxArrangement
import org.junit.Assert.assertEquals
import org.junit.Test

class WxScaleTest {
    @Test fun mockupCardIsScaleOne() = assertEquals(1f, wxScale(WxArrangement.FULL, 408f, 258f), 1e-6f)

    @Test fun aWideBrickScalesByHeight() = assertEquals(0.5f, wxScale(WxArrangement.FULL, 1000f, 129f), 1e-6f)

    @Test fun aNarrowBrickScalesByWidth() = assertEquals(0.5f, wxScale(WxArrangement.FULL, 204f, 1000f), 1e-6f)

    @Test fun theRowConditionNeedsMoreWidth() {
        val plain = wxScale(WxArrangement.ROW, 300f, 100f)
        val withCondition = wxScale(WxArrangement.ROW, 300f, 100f, rowCondition = true)
        assertEquals(1f, plain, 1e-6f)
        assertEquals(300f / 360f, withCondition, 1e-6f)
    }

    /** WIDE in FULL's units: outer height 258 (inner 230 + 2 × 14), so equal heights give equal scales. */
    @Test fun wideScalesLikeFullByHeight() {
        assertEquals(345f / 258f, wxScale(WxArrangement.WIDE, 1000f, 345f), 1e-6f)
        assertEquals(wxScale(WxArrangement.FULL, 1000f, 345f), wxScale(WxArrangement.WIDE, 1000f, 345f), 1e-6f)
    }
}
