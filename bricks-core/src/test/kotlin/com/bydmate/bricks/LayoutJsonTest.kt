package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
            brick("a", "radar", "standard", CellRect(0, 0, 3, 2)),
            brick("b", "battery", "onkyo", CellRect(3, 0, 3, 2))))))
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)!!
        assertEquals(listOf("b"), out.pages[0].bricks.map { it.id })
        assertEquals("standard", out.pages[0].bricks[0].designId)
    }

    @Test fun overlapAndOutOfBoundsRelocated() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", listOf(
            brick("a", "battery", "standard", CellRect(0, 0, 4, 3)),
            brick("b", "climate", "standard", CellRect(2, 1, 4, 3)),
            brick("c", "climate", "standard", CellRect(10, 0, 4, 3))))))
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)!!
        val rects = out.pages[0].bricks.map { it.rect }
        assertEquals(listOf("a", "b", "c"), out.pages[0].bricks.map { it.id })
        assertEquals(CellRect(0, 0, 4, 3), rects[0])
        assertTrue(rects.all { sizeOf(it) != null && Grid.inBounds(it) })
        assertTrue(rects.indices.all { i -> rects.indices.all { j -> i == j || !Grid.overlaps(rects[i], rects[j]) } })
    }

    @Test fun nothingFitsDropsBrick() {
        val full = listOf(CellRect(0, 0, 6, 4), CellRect(6, 0, 6, 4), CellRect(0, 4, 3, 2), CellRect(3, 4, 3, 2),
            CellRect(6, 4, 3, 2), CellRect(9, 4, 3, 2)).mapIndexed { i, r -> Triple("f$i", "battery", r) }
        val raw = v1(*full.toTypedArray(), Triple("z", "battery", CellRect(0, 0, 3, 2)))
        assertEquals(6, LayoutJson.decode(raw, all, std)!!.pages[0].bricks.size)
    }

    @Test fun atMostFivePages() {
        val l = BrickLayout(pages = (1..7).map {
            BrickPage("p$it", listOf(brick("b$it", "battery", "standard", CellRect(0, 0, 3, 2))))
        })
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)!!
        assertEquals(5, out.pages.size)
        assertEquals(listOf("p1", "p2", "p3", "p4", "p5"), out.pages.map { it.id })
    }

    @Test fun allBricksUnknownGivesNull() {
        val l = BrickLayout(pages = listOf(BrickPage("p1", listOf(
            brick("a", "radar", "standard", CellRect(0, 0, 3, 2))))))
        assertNull(LayoutJson.decode(LayoutJson.encode(l), known, designs))
    }

    @Test fun emptyPageKeptWhenOthersNonEmpty() {
        val l = BrickLayout(pages = listOf(
            BrickPage("p1", emptyList()),
            BrickPage("p2", listOf(brick("a", "battery", "standard", CellRect(0, 0, 3, 2))))))
        val out = LayoutJson.decode(LayoutJson.encode(l), known, designs)
        assertNotNull(out)
        assertEquals(listOf("p1", "p2"), out!!.pages.map { it.id })
    }

    @Test fun unknownFieldsIgnored() {
        val raw = """{"version":1,"future":1,"pages":[{"id":"p","x":2,"bricks":[
            {"id":"a","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2,"zzz":true,"settings":{"q":1}}]}]}"""
        assertEquals(1, LayoutJson.decode(raw, known, designs)!!.pages[0].bricks.size)
    }

    @Test fun hugeCoordinatesRejected() {
        val raw = """{"version":1,"pages":[{"id":"p","bricks":[
            {"id":"a","type":"battery","design":"standard","col":2147483647,"row":0,"w":3,"h":2},
            {"id":"b","type":"battery","design":"standard","col":0,"row":2147483647,"w":3,"h":2},
            {"id":"c","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2}]}]}"""
        val bricks = LayoutJson.decode(raw, known, designs)!!.pages[0].bricks
        assertEquals(listOf("a", "b", "c"), bricks.map { it.id })
        assertTrue(bricks.all { Grid.inBounds(it.rect) && sizeOf(it.rect) != null })
    }

    @Test fun nonFiniteThresholdsDecodeToNullAndEncodeSafely() {
        val raw = """{"version":1,"pages":[{"id":"p","bricks":[
            {"id":"a","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2,
             "settings":{"thresholds":{"x":{"warn":"abc","alarm":5}}}}]}]}"""
        val l = LayoutJson.decode(raw, known, designs)!!
        assertEquals(Thresholds(null, 5.0, true), l.pages[0].bricks[0].settings.thresholds["x"])
        val bad = BrickLayout(pages = listOf(BrickPage("p", listOf(BrickInstance("a", "battery", "standard",
            CellRect(0, 0, 3, 2), BrickSettings(thresholds = mapOf("x" to Thresholds(Double.NaN, Double.POSITIVE_INFINITY))))))))
        val back = LayoutJson.decode(LayoutJson.encode(bad), known, designs)!!
        assertEquals(Thresholds(null, null, true), back.pages[0].bricks[0].settings.thresholds["x"])
    }

    @Test fun nullAndNonStringEntriesSkipped() {
        val raw = """{"version":1,"pages":[{"id":"p","bricks":[
            {"id":"a","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2,
             "settings":{"metrics":["m",null,{"a":1}],"views":{"k":null,"j":"v"},"extra":{"k":{"z":1},"j":"v"}}}]}]}"""
        val s = LayoutJson.decode(raw, known, designs)!!.pages[0].bricks[0].settings
        assertEquals(listOf("m"), s.metrics)
        assertEquals(mapOf("j" to "v"), s.views)
        assertEquals(mapOf("j" to "v"), s.extra)
    }

    private val all = BrickTypes.ALL.map { it.id }.toSet()
    private val std: (String) -> Set<String> = { setOf(STANDARD_DESIGN) }
    private fun v1(vararg b: Triple<String, String, CellRect>) = LayoutJson.encode(BrickLayout(1, listOf(
        BrickPage("page-1", b.map { BrickInstance(it.first, it.second, STANDARD_DESIGN, it.third) }))))

    @Test fun migratesPlanOneEvTemplate() {
        val raw = v1(
            Triple("t-battery", "battery", CellRect(0, 0, 4, 3)), Triple("t-climate", "climate", CellRect(4, 0, 4, 3)),
            Triple("t-trip", "trip", CellRect(8, 0, 4, 3)), Triple("t-player", "player", CellRect(0, 3, 6, 3)),
            Triple("t-single", "single", CellRect(6, 3, 3, 3)), Triple("t-buttons", "buttons", CellRect(9, 3, 3, 3)),
        )
        val l = LayoutJson.decode(raw, all, std)!!
        assertEquals(2, l.version)
        assertEquals(listOf(
            CellRect(0, 0, 4, 3), CellRect(4, 0, 4, 3), CellRect(8, 0, 4, 3),
            CellRect(0, 3, 4, 3),
            CellRect(6, 3, 3, 3), CellRect(9, 3, 3, 3),
        ), l.pages[0].bricks.map { it.rect })
    }
    @Test fun snapsHugeAndRelocatesCornerBrick() {
        val l = LayoutJson.decode(v1(
            Triple("a", "battery", CellRect(0, 0, 12, 6)),
        ), all, std)!!
        assertEquals(CellRect(0, 0, 6, 4), l.pages[0].bricks[0].rect)
        val c = LayoutJson.decode(v1(Triple("x", "single", CellRect(11, 5, 1, 1))), all, std)!!
        assertEquals(CellRect(11, 5, 1, 1), c.pages[0].bricks[0].rect)
    }
    @Test fun playerOneByOneSnapsToTwoByOne() {
        val l = LayoutJson.decode(v1(Triple("p", "player", CellRect(11, 5, 1, 1))), all, std)!!
        assertEquals(CellRect(0, 0, 2, 1), l.pages[0].bricks[0].rect)
    }
    @Test fun newSizesRoundTripAtVersion2() {
        val l = BrickLayout(pages = listOf(BrickPage("p", listOf(
            BrickInstance("a", "battery", STANDARD_DESIGN, CellRect(0, 0, 3, 1)),
            BrickInstance("b", "battery", STANDARD_DESIGN, CellRect(3, 0, 4, 4)),
            BrickInstance("c", "climate", STANDARD_DESIGN, CellRect(11, 5, 1, 1))))))
        val back = LayoutJson.decode(LayoutJson.encode(l), all, std)!!
        assertEquals(l, back); assertEquals(2, back.version)
    }
    @Test fun newTypesRoundTripAtVersion2() {
        val l = BrickLayout(pages = listOf(BrickPage("p", listOf(
            BrickInstance("a", "tyres", STANDARD_DESIGN, CellRect(0, 0, 3, 2)),
            BrickInstance("b", "photos", STANDARD_DESIGN, CellRect(3, 0, 4, 3), BrickSettings(extra = mapOf("interval" to "12"))),
            BrickInstance("c", "navigator", STANDARD_DESIGN, CellRect(11, 5, 1, 1))))))
        val back = LayoutJson.decode(LayoutJson.encode(l), all, std)!!
        assertEquals(l, back); assertEquals(2, back.version)
    }
    @Test fun photosOneByOneSnapsToAllowed() {
        val l = LayoutJson.decode(v1(Triple("f", "photos", CellRect(0, 0, 1, 1))), all, std)!!
        assertEquals(CellRect(0, 0, 3, 2), l.pages[0].bricks[0].rect)
    }
    @Test fun fourByTwoSurvivesDecode() {
        val l = BrickLayout(pages = listOf(BrickPage("p", listOf(
            BrickInstance("a", "battery", STANDARD_DESIGN, CellRect(2, 1, 4, 2))))))
        assertEquals(l, LayoutJson.decode(LayoutJson.encode(l), all, std))
    }
    @Test fun savedSmlUnchanged() = listOf(true, false).forEach { phev ->
        val t = Templates.default(phev); assertEquals(t, LayoutJson.decode(LayoutJson.encode(t), all, std))
    }
    @Test fun duplicateAndBlankIdsRenamed() {
        val raw = v1(Triple("a", "trip", CellRect(0, 0, 3, 2)), Triple("a", "trip", CellRect(3, 0, 3, 2)), Triple("", "trip", CellRect(6, 0, 3, 2)))
        assertEquals(listOf("a", "b-trip-1", "b-trip-2"), LayoutJson.decode(raw, all, std)!!.pages[0].bricks.map { it.id })
    }
    @Test fun emptyPagesKept() {
        val l = LayoutJson.decode("""{"version":2,"pages":[{"id":"p1","bricks":[]}]}""", all, std)
        assertEquals(BrickLayout(2, listOf(BrickPage("p1", emptyList()))), l)
    }
    @Test fun nonStringHeroIgnored() {
        val raw = """{"version":2,"pages":[{"id":"p","bricks":[{"id":"a","type":"trip","design":"standard","col":0,"row":0,"w":3,"h":2,"settings":{"hero":5,"title":true}}]}]}"""
        val s = LayoutJson.decode(raw, all, std)!!.pages[0].bricks[0].settings
        assertNull(s.hero); assertNull(s.title)
    }
    @Test fun newIdsSkipTaken() {
        assertEquals("b-trip-2", newBrickId(setOf("b-trip-1"), "trip"))
        assertEquals("page-3", newPageId(setOf("page-1", "page-2")))
    }
}
