package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class PagesTest {
    @Test fun addUpToFive() {
        var l = Templates.default(false)
        repeat(3) { l = Pages.add(l)!! }; assertEquals(5, l.pages.size); assertNull(Pages.add(l))
        assertEquals("page-3", Pages.add(Templates.default(false))!!.pages.last().id)
    }
    @Test fun cannotRemoveLastPage() = assertNull(Pages.remove(BrickLayout(pages = listOf(BrickPage("p", emptyList()))), 0))
    @Test fun moveReorders() = assertEquals(listOf("page-2", "page-1"), Pages.move(Templates.default(true), 0, 1).pages.map { it.id })
    @Test fun templateReplacesPageWithFreshIds() {
        val base = Templates.default(false)
        val l = Pages.applyTemplate(base, 1, Templates.default(false), whole = false)
        assertEquals("page-2", l.pages[1].id)
        assertEquals(base.pages[0].bricks.map { it.typeId to it.rect }, l.pages[1].bricks.map { it.typeId to it.rect })
        val ids = l.pages.flatMap { p -> p.bricks.map { it.id } }; assertEquals(ids.size, ids.toSet().size)
        assertEquals(Templates.default(true), Pages.applyTemplate(base, 0, Templates.default(true), whole = true))
    }

    // A retired home screen comes back as its brick on a page of its own, the first one (owner 2026-12-10).
    @Test fun frontTileGoesFirstOnAPageOfItsOwn() {
        val base = Templates.default(false)
        val extra = mapOf("grTall" to "player,trips,range")
        val l = Pages.withFrontTile(base, BrickTypes.GRAPHITE, extra)
        assertEquals(base.pages.size + 1, l.pages.size)
        assertEquals(base.pages, l.pages.drop(1))
        val brick = l.pages[0].bricks.single()
        assertEquals(BrickTypes.GRAPHITE, brick.typeId)
        assertEquals(CellRect(0, 0, 12, 6), brick.rect)
        assertEquals(STANDARD_DESIGN, brick.designId)
        assertEquals(extra, brick.settings.extra)
        assertFalse(l.pages[0].id in base.pages.map { it.id })
        val ids = l.pages.flatMap { p -> p.bricks.map { it.id } }; assertEquals(ids.size, ids.toSet().size)
    }
    @Test fun frontTileLeavesALayoutThatHasTheBrick() {
        val withIt = Pages.withFrontTile(Templates.default(true), BrickTypes.TWO_ENERGIES)
        val moved = Pages.move(withIt, 0, 2)
        assertEquals(moved, Pages.withFrontTile(moved, BrickTypes.TWO_ENERGIES))
    }
    @Test fun frontTileNeedsRoomForAPage() {
        var l = Templates.default(false)
        repeat(3) { l = Pages.add(l)!! }
        assertEquals(l, Pages.withFrontTile(l, BrickTypes.GRAPHITE))
    }
}
