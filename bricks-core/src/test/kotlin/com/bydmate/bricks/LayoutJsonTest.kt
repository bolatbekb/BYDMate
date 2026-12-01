package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutJsonTest {
    private val known = setOf("battery", "climate")
    private val designs: (String) -> Set<String> = { setOf("standard") }

    private fun brick(id: String, type: String, design: String, r: CellRect) =
        BrickInstance(id, type, design, r)

    @Test fun roundTrip() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", listOf(
            BrickInstance("a", "battery", "standard", CellRect(0, 0, 4, 3),
                BrickSettings(metrics = listOf("bat.soc", "bat.power"), hero = "bat.soc",
                    views = mapOf("bat.soc" to "ring"), thresholds = mapOf("bat.soc" to Thresholds(20.0, 10.0, above = false)),
                    title = "Моя ВВБ", extra = mapOf("k" to "v")))))))
        assertEquals(l, LayoutJson.decode(LayoutJson.encode(l), known, designs))
    }

    @Test fun garbageIsNull() {
        assertNull(LayoutJson.decode(null, known, designs))
        assertNull(LayoutJson.decode("", known, designs))
        assertNull(LayoutJson.decode("{\"pages\":[", known, designs))
        assertNull(LayoutJson.decode("{\"version\":99,\"pages\":[]}", known, designs))
    }

    @Test fun unknownTypeSkippedUnknownDesignFallsBack() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", listOf(
            brick("a", "radar", "standard", CellRect(0, 0, 2, 2)),
            brick("b", "battery", "onkyo", CellRect(2, 0, 2, 2))))))
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)!!
        assertEquals(listOf("b"), out.pages[0].bricks.map { it.id })
        assertEquals("standard", out.pages[0].bricks[0].designId)
    }

    @Test fun overlapAndOutOfBoundsSkipped() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", listOf(
            brick("a", "battery", "standard", CellRect(0, 0, 4, 3)),
            brick("b", "climate", "standard", CellRect(2, 1, 4, 3)),
            brick("c", "climate", "standard", CellRect(10, 0, 4, 1))))))
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)!!
        assertEquals(listOf("a"), out.pages[0].bricks.map { it.id })
    }

    @Test fun atMostFivePages() {
        val l = BrickLayout(pages = (1..7).map {
            BrickPage("p$it", listOf(brick("b$it", "battery", "standard", CellRect(0, 0, 2, 2))))
        })
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)!!
        assertEquals(5, out.pages.size)
        assertEquals(listOf("p1", "p2", "p3", "p4", "p5"), out.pages.map { it.id })
    }

    @Test fun allBricksUnknownGivesNull() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", listOf(
            brick("a", "radar", "standard", CellRect(0, 0, 2, 2))))))
        assertNull(LayoutJson.decode(LayoutJson.encode(l), known, designs))
    }

    @Test fun emptyPageKeptWhenOthersNonEmpty() {
        val l = BrickLayout(pages = listOf(
            BrickPage("p1", emptyList()),
            BrickPage("p2", listOf(brick("a", "battery", "standard", CellRect(0, 0, 2, 2))))))
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)
        assertNotNull(out)
        assertEquals(listOf("p1", "p2"), out!!.pages.map { it.id })
    }

    @Test fun unknownFieldsIgnored() {
        val raw = """{"version":1,"future":1,"pages":[{"id":"p","x":2,"bricks":[
            {"id":"a","type":"battery","design":"standard","col":0,"row":0,"w":2,"h":2,"zzz":true,"settings":{"q":1}}]}]}"""
        assertEquals(1, LayoutJson.decode(raw, known, designs)!!.pages[0].bricks.size)
    }

    @Test fun hugeCoordinatesRejected() {
        val raw = """{"version":1,"pages":[{"id":"p","bricks":[
            {"id":"a","type":"battery","design":"standard","col":2147483647,"row":0,"w":2,"h":1},
            {"id":"b","type":"battery","design":"standard","col":0,"row":2147483647,"w":1,"h":2},
            {"id":"c","type":"battery","design":"standard","col":0,"row":0,"w":2,"h":2}]}]}"""
        assertEquals(listOf("c"), LayoutJson.decode(raw, known, designs)!!.pages[0].bricks.map { it.id })
    }

    @Test fun nonFiniteThresholdsDecodeToNullAndEncodeSafely() {
        val raw = """{"version":1,"pages":[{"id":"p","bricks":[
            {"id":"a","type":"battery","design":"standard","col":0,"row":0,"w":2,"h":2,
             "settings":{"thresholds":{"x":{"warn":"abc","alarm":5}}}}]}]}"""
        val l = LayoutJson.decode(raw, known, designs)!!
        assertEquals(Thresholds(null, 5.0, true), l.pages[0].bricks[0].settings.thresholds["x"])
        val bad = BrickLayout(pages = listOf(BrickPage("p", listOf(BrickInstance("a", "battery", "standard",
            CellRect(0, 0, 2, 2), BrickSettings(thresholds = mapOf("x" to Thresholds(Double.NaN, Double.POSITIVE_INFINITY))))))))
        val back = LayoutJson.decode(LayoutJson.encode(bad), known, designs)!!
        assertEquals(Thresholds(null, null, true), back.pages[0].bricks[0].settings.thresholds["x"])
    }

    @Test fun nullAndNonStringEntriesSkipped() {
        val raw = """{"version":1,"pages":[{"id":"p","bricks":[
            {"id":"a","type":"battery","design":"standard","col":0,"row":0,"w":2,"h":2,
             "settings":{"metrics":["m",null,{"a":1}],"views":{"k":null,"j":"v"},"extra":{"k":{"z":1},"j":"v"}}}]}]}"""
        val s = LayoutJson.decode(raw, known, designs)!!.pages[0].bricks[0].settings
        assertEquals(listOf("m"), s.metrics)
        assertEquals(mapOf("j" to "v"), s.views)
        assertEquals(mapOf("j" to "v"), s.extra)
    }
}
