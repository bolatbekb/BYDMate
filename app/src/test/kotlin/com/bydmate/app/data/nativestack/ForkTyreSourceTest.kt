package com.bydmate.app.data.nativestack

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * fork: on the owner's Leopard the Instrument tyre-pressure symbols answer tenths of a bar (24 = 2.4 bar, seen on a
 * Leopard 8 record), which the author's 5.0.0 read as 24 kPa and alerted «0.24 бар» (2026-12-11). Since 5.0.1 the
 * author probes the Tyre module first and takes the Instrument only as a fallback in kPa (#539): a Leopard keeps the
 * Tyre module, and an Instrument in kPa still serves a car whose Tyre module is silent (Di150VCP, #513).
 */
class ForkTyreSourceTest {
    private val catalog = FidCatalog(
        mapOf(
            "Tyre.TYRE_PRESSURE_VALUE_LEFT_FRONT" to -1728052956,
            "Tyre.TYRE_PRESSURE_VALUE_RIGHT_FRONT" to -1728052952,
            "Tyre.TYRE_PRESSURE_VALUE_LEFT_REAR" to -1728052948,
            "Tyre.TYRE_PRESSURE_VALUE_RIGHT_REAR" to -1728052944,
            "Instrument.INSTRUMENT_2IN1_LF_TYRE_PRESSURE" to 1246781456,
            "Instrument.INSTRUMENT_2IN1_RF_TYRE_PRESSURE" to 1246781468,
            "Instrument.INSTRUMENT_2IN1_LB_TYRE_PRESSURE" to 1246781480,
            "Instrument.INSTRUMENT_2IN1_RB_TYRE_PRESSURE" to 1246781492,
        ),
        mapOf("TYRE" to 1016, "INSTRUMENT" to 1007),
    )

    /** The Instrument module answers [instrument], the Tyre module [tyre] (null = silent); every other read a plausible 5. */
    private fun probe(instrument: Int, tyre: Int? = TYRE_KPA) = FidProbe { requests ->
        requests.map { r ->
            when {
                r.device == INSTRUMENT -> instrument
                r.device == TYRE -> tyre
                r.transact == FLOAT_TRANSACT -> java.lang.Float.floatToRawIntBits(5.0f)
                else -> 5
            }
        }
    }

    @Test
    fun `a Leopard instrument in tenths of a bar keeps the tyre module`() = runTest {
        val outcome = FidResolver.resolve(FidMap.all, catalog, probe(instrument = 24), "test")
        TYRES.forEach { field ->
            assertEquals("device for $field", TYRE, outcome.table.device(field))
            assertEquals("fid for $field", FidMap.byField.getValue(field).fid, outcome.table.fid(field))
        }
    }

    @Test
    fun `a silent tyre module falls back to an instrument in kPa`() = runTest {
        val outcome = FidResolver.resolve(FidMap.all, catalog, probe(instrument = 245, tyre = null), "test")
        TYRES.forEach { field -> assertEquals("device for $field", INSTRUMENT, outcome.table.device(field)) }
    }

    private companion object {
        const val TYRE = 1016
        const val INSTRUMENT = 1007
        const val TYRE_KPA = 240
        const val FLOAT_TRANSACT = 7
        val TYRES = listOf("tirePressFL", "tirePressFR", "tirePressRL", "tirePressRR")
    }
}
