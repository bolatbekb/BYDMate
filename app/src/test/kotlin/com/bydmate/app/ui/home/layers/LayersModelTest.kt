package com.bydmate.app.ui.home.layers

import androidx.compose.ui.geometry.Offset
import com.bydmate.bricks.TankCurve
import com.bydmate.bricks.TankFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale
import kotlin.math.roundToInt

class LayersModelTest {
    @Test
    fun `kwh held prefers the BMS figure, else charge times capacity`() {
        assertEquals(18.8, LayersModel.kwhHeld(18.8, 59, 31.8)!!, 1e-9)
        assertEquals(31.8 * 0.59, LayersModel.kwhHeld(null, 59, 31.8)!!, 1e-9)
        assertEquals(31.8 * 0.59, LayersModel.kwhHeld(0.0, 59, 31.8)!!, 1e-9)
        assertEquals(31.8, LayersModel.kwhHeld(40.0, 59, 31.8)!!, 1e-9)
        assertNull(LayersModel.kwhHeld(null, 59, null))
        assertNull(LayersModel.kwhHeld(null, null, 31.8))
    }

    @Test
    fun `soh shrinks the derived estimate but never the real BMS figure`() {
        // derived: 59 % of the worn pack (31.8 × 0.96)
        assertEquals(31.8 * 0.96 * 0.59, LayersModel.kwhHeld(0.0, 59, 31.8, sohPct = 96.0)!!, 1e-9)
        // a live BMS figure is real energy already — SoH is not applied on top of it
        assertEquals(18.8, LayersModel.kwhHeld(18.8, 59, 31.8, sohPct = 96.0)!!, 1e-9)
    }

    @Test
    fun `to full never goes below zero`() {
        assertEquals(13.0, LayersModel.toFull(18.8, 31.8)!!, 1e-9)
        assertEquals(0.0, LayersModel.toFull(33.0, 31.8)!!, 1e-9)
        assertNull(LayersModel.toFull(null, 31.8))
    }

    @Test
    fun `soh shrinks to full the same way it shrinks held, so a full worn pack reads zero`() {
        // worn usable = 31.8 × 0.90 = 28.62; to full from 18.8 held = 28.62 − 18.8
        assertEquals(31.8 * 0.90 - 18.8, LayersModel.toFull(18.8, 31.8, sohPct = 90.0)!!, 1e-9)
        // a full worn battery (held == usable) → 0, never the old cap × (1 − SoH) = 3.18
        assertEquals(0.0, LayersModel.toFull(31.8 * 0.90, 31.8, sohPct = 90.0)!!, 1e-9)
        // no SoH keeps the nominal figure (tank caller path, no wear)
        assertEquals(13.0, LayersModel.toFull(18.8, 31.8)!!, 1e-9)
    }

    @Test
    fun `litres follow the tank size`() {
        assertEquals(40.67, LayersModel.litres(49, 83.0)!!, 1e-9)
        assertNull(LayersModel.litres(49, null))
        assertNull(LayersModel.litres(null, 83.0))
    }

    private val bottomHeavy = TankCurve(60.0, List(10) { if (it < 5) 7.2 else 4.8 }, List(10) { if (it < 5) 3 else 1 }, 0.0)

    @Test
    fun `litres follow the curve, linear without one or with a stale one`() {
        assertEquals(36.0, LayersModel.litres(50, 60.0, bottomHeavy)!!, 1e-9)
        assertEquals(30.0, LayersModel.litres(50, 60.0, null)!!, 1e-9)
        assertEquals(25.0, LayersModel.litres(50, 50.0, bottomHeavy)!!, 1e-9)
    }

    @Test
    fun `tank scale reads the curve's litres`() {
        // slices 2, 4 … 12 of 12 → 17, 33, 50, 67, 83, 100 %
        // «≈» where the curve is not yet confident (50 % is in the 50–60 % bin, then 67 %, 83 %);
        // full is the tank volume itself, never an estimate
        assertEquals(listOf("12 л", "24 л", "≈36 л", "≈44 л", "≈52 л", "60 л"), LayersModel.tankScale(60.0, "л", bottomHeavy))
        // no curve, or a stale one: the old labels
        assertEquals(LayersModel.tankScale(83.0, "л"), LayersModel.tankScale(83.0, "л", null))
        assertEquals(listOf("10 л", "20 л", "30 л", "40 л", "50 л", "60 л"), LayersModel.tankScale(60.0, "л", TankCurve(50.0, List(10) { 5.0 }, List(10) { 3 }, 0.0)))
    }

    @Test
    fun `day one labels are the old linear ones`() {
        // the label sits at a fractional % (2/12 …): rounding it to whole % first moved 45 L's 37 to 38
        for (v in listOf(45.0, 53.0, 65.0)) {
            val old = List(LayersModel.TANK_LABELS) { i -> "${(v * (i + 1) * 2 / 12).roundToInt()} л" }
            assertEquals(old, LayersModel.tankScale(v, "л"))
            assertEquals(old, LayersModel.tankScale(v, "л", null))
            val linear = TankFit.fit(emptyList(), v)!!
            assertEquals(old, LayersModel.tankScale(v, "л", linear).map { it.removePrefix("≈") })
        }
    }

    @Test
    fun `tank scale reads litres, or percent without a tank size`() {
        assertEquals(listOf("14 л", "28 л", "42 л", "55 л", "69 л", "83 л"), LayersModel.tankScale(83.0, "л"))
        assertEquals(listOf("16 %", "33 %", "50 %", "66 %", "83 %", "100 %"), LayersModel.tankScale(null, "л"))
    }

    @Test
    fun `numbers format for the screen`() {
        assertEquals("18,8", LayersModel.dec1(18.84, Locale("ru")))
        assertEquals("—", LayersModel.dec1(null))
        assertEquals("1\u2009850", LayersModel.rpm(1850))
        assertEquals("16\u2009000", LayersModel.rpm(16000))
        assertEquals("—", LayersModel.rpm(null))
        assertEquals(0.5f, LayersModel.share(3000, 6000), 1e-6f)
        assertEquals(1f, LayersModel.share(9000, 6000), 1e-6f)
        assertEquals(0f, LayersModel.share(null, 6000), 1e-6f)
    }

    @Test
    fun `hull keeps only the outline`() {
        val square = listOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 10f), Offset(0f, 10f), Offset(5f, 5f), Offset(3f, 7f))
        assertEquals(setOf(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 10f), Offset(0f, 10f)), hull(square).toSet())
    }

    @Test
    fun `camera puts the floor origin at its centre and the mirror flips height`() {
        val cam = Cam(cx = 300f, cy = 478f)
        assertEquals(Offset(300f, 478f), cam.p(0f, 0f, 0f))
        val up = cam.p(0f, 100f, 0f)
        val down = cam.mirror().p(0f, 100f, 0f)
        assertEquals(478f - (up.y - 478f), down.y, 1e-3f)
    }
}
