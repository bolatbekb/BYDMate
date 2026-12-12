package com.bydmate.app.ui.home.bricks.custom.cluster

import com.bydmate.app.ui.skin.LIGHT_SKINS
import com.bydmate.app.ui.theme.Skins
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-12-12: on a light scheme the dials cast a narrow faint shadow, not a wide grey ring; dark schemes keep theirs. */
class ClusterLightShadowTest {
    @Test fun lightSchemesHaveAFaintShadow() {
        LIGHT_SKINS.forEach { assertTrue(it.id, discShadow(it.palette).alpha <= 0.1f) }
        assertTrue(LIGHT_SHADOW <= 10f)
    }

    @Test fun darkSchemesKeepTheirShadow() {
        Skins.ALL.forEach { assertEquals(it.id, 0.65f, discShadow(it.palette).alpha, 0.01f) }
    }
}
