package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTemplatesTest {
    private val types = BrickTypes.ALL.map { it.id }.toSet()
    private val designs: (String) -> Set<String> = { id -> BrickTypes.byId(id)?.designs?.map { it.id }?.toSet().orEmpty() }
    private fun decode(raw: String?) = PageTemplates.decode(raw, types, designs)

    private val weather = BrickInstance(
        "w1", BrickTypes.WEATHER, STANDARD_DESIGN, CellRect(0, 0, 3, 2),
        BrickSettings(extra = mapOf("city" to "Алматы", "lat" to "43.24", "lon" to "76.95")),
    )
    private val battery = BrickInstance(
        "b1", BrickTypes.BATTERY, STANDARD_DESIGN, CellRect(3, 0, 4, 3),
        BrickSettings(metrics = listOf("bat.soc", "bat.power"), views = mapOf("bat.power" to "graph15"), title = "Моя ВВБ"),
    )
    private val page = BrickPage("page-1", listOf(weather, battery))

    @Test fun roundTripKeepsBricksAndTheirSettings() {
        val list = listOf(PageTemplate("Дорога", page))
        val back = decode(PageTemplates.encode(list))
        assertEquals(1, back.size)
        assertEquals("Дорога", back[0].name)
        assertEquals(page.bricks.map { it.typeId to it.rect }, back[0].page.bricks.map { it.typeId to it.rect })
        assertEquals(page.bricks.map { it.settings }, back[0].page.bricks.map { it.settings })
    }

    @Test fun unreadableGivesNone() {
        assertEquals(emptyList<PageTemplate>(), decode(null))
        assertEquals(emptyList<PageTemplate>(), decode(""))
        assertEquals(emptyList<PageTemplate>(), decode("{not json"))
        assertEquals(emptyList<PageTemplate>(), decode("""{"version":99,"templates":[]}"""))
        assertEquals(emptyList<PageTemplate>(), decode("""{"version":1}"""))
    }

    @Test fun aBadTemplateFallsAwayTheOthersStay() {
        val good = JSONish.template("Хорошая", """{"id":"b","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2}""")
        val unknown = JSONish.template("Чужая", """{"id":"x","type":"noSuchType","design":"standard","col":0,"row":0,"w":3,"h":2}""")
        val mixed = JSONish.template(
            "Смесь",
            """{"id":"x","type":"noSuchType","design":"standard","col":0,"row":0,"w":3,"h":2},""" +
                """{"id":"c","type":"clock","design":"standard","col":3,"row":0,"w":3,"h":2}""",
        )
        val noName = JSONish.template("  ", """{"id":"b","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2}""")
        val back = decode("""{"version":1,"templates":[$good,$unknown,"junk",$mixed,$noName]}""")
        assertEquals(listOf("Хорошая", "Смесь"), back.map { it.name })
        // the unknown brick is dropped, the known one of the same template stays
        assertEquals(listOf("clock"), back[1].page.bricks.map { it.typeId })
    }

    @Test fun atMostTen() {
        var list = emptyList<PageTemplate>()
        repeat(PageTemplates.MAX) { i -> list = PageTemplates.add(list, "T$i", page)!! }
        assertEquals(10, list.size)
        assertNull(PageTemplates.add(list, "Одиннадцатая", page))
        // more than ten in the stored text: the first ten are read
        val eleven = PageTemplates.encode(list).replace("\"templates\":[", "\"templates\":[" + JSONish.template("Лишняя",
            """{"id":"b","type":"battery","design":"standard","col":0,"row":0,"w":3,"h":2}""") + ",")
        assertEquals(10, decode(eleven).size)
    }

    @Test fun addRefusesAnEmptyPageOrName() {
        assertNull(PageTemplates.add(emptyList(), "Пустая", BrickPage("p", emptyList())))
        assertNull(PageTemplates.add(emptyList(), "   ", page))
        val long = "Я".repeat(60)
        assertEquals(PageTemplates.NAME_MAX, PageTemplates.add(emptyList(), "  $long  ", page)!!.single().name.length)
        assertEquals("Дорога", PageTemplates.add(emptyList(), "  Дорога ", page)!!.single().name)
    }

    @Test fun removeByIndex() {
        val list = listOf(PageTemplate("A", page), PageTemplate("B", page), PageTemplate("C", page))
        assertEquals(listOf("A", "C"), PageTemplates.remove(list, 1).map { it.name })
        assertEquals(list, PageTemplates.remove(list, 7))
        assertEquals(list, PageTemplates.remove(list, -1))
    }

    @Test fun defaultNameIsTheNextFreeNumber() {
        val named = { n: Int -> "Моя страница $n" }
        assertEquals("Моя страница 1", PageTemplates.defaultName(emptyList(), named))
        val two = listOf(PageTemplate("Моя страница 1", page), PageTemplate("Дорога", page))
        assertEquals("Моя страница 3", PageTemplates.defaultName(two, named))
        val taken = listOf(PageTemplate("Моя страница 2", page))
        assertEquals("Моя страница 3", PageTemplates.defaultName(taken, named))
    }

    @Test fun appliedToOnePageWithFreshIds() {
        val layout = BrickLayout(pages = listOf(BrickPage("p1", listOf(battery)), BrickPage("p2", emptyList())))
        val next = Pages.applyTemplate(layout, 1, PageTemplates.asLayout(PageTemplate("Дорога", page)), whole = false)
        assertEquals(listOf(battery), next.pages[0].bricks)
        assertEquals(page.bricks.map { it.typeId }, next.pages[1].bricks.map { it.typeId })
        // the battery of page 1 keeps its id; the copy on page 2 gets another one
        assertTrue(next.pages[1].bricks.none { it.id == battery.id })
        assertNotEquals(next.pages[1].bricks[0].id, next.pages[1].bricks[1].id)
    }

    @Test fun onAnEvThePhevOnlyBricksFallAway() {
        val engine = BrickInstance("e", BrickTypes.ENGINE, STANDARD_DESIGN, CellRect(4, 3, 4, 3))
        val t = PageTemplate("PHEV", BrickPage("p", listOf(battery, engine)))
        assertEquals(t, PageTemplates.forCar(t, isPhev = true))
        assertEquals(listOf("battery"), PageTemplates.forCar(t, isPhev = false).page.bricks.map { it.typeId })
        // only PHEV bricks: nothing left on an EV
        assertTrue(PageTemplates.forCar(PageTemplate("Двигатель", BrickPage("p", listOf(engine))), isPhev = false).page.bricks.isEmpty())
    }

    /** Hand-written template JSON for the forgiving-reading tests. */
    private object JSONish {
        fun template(name: String, bricks: String) =
            """{"name":"$name","layout":{"version":2,"pages":[{"id":"page-1","bricks":[$bricks]}]}}"""
    }
}
