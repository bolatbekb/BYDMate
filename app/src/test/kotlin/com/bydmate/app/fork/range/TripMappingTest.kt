package com.bydmate.app.fork.range

import com.bydmate.app.data.local.entity.TripEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TripMappingTest {
    @Test fun mapsFields() {
        val t = TripEntity(startTs = 0, distanceKm = 50.0, kwhConsumed = 9.0, fuelLiters = 0.0, hevKm = 0.0)
            .toConsumption()
        assertEquals(50.0, t.distanceKm!!, 0.0)
        assertEquals(9.0, t.kwhConsumed!!, 0.0)
        assertEquals(0.0, t.hevKm!!, 0.0)
    }
}
