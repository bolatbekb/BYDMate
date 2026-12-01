package com.bydmate.bricks

import org.junit.Assert.assertEquals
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
}
