package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private val S = BrickSize.S
private val M = BrickSize.M
private val C1x1 = BrickSize.C1x1
private fun b(id: String, c: Int, r: Int, s: BrickSize, t: String = "battery") =
    BrickInstance(id, t, STANDARD_DESIGN, CellRect(c, r, s.w, s.h))
private fun page(vararg bs: BrickInstance) = BrickPage("p1", bs.toList())
private fun lay(vararg bs: BrickInstance) = BrickLayout(pages = listOf(page(*bs)))
private fun fullPage() = page(*(0 until 12).map { i -> b(('a' + i).toString(), (i % 4) * 3, (i / 4) * 2, S) }.toTypedArray())

class PushTest {
    @Test fun freeTargetMovesOnlyDragged() = assertEquals(
        mapOf("a" to CellRect(6, 0, 3, 2)), Push.plan(page(b("a", 0, 0, S), b("x", 0, 3, S)), "a", CellRect(6, 0, 3, 2)))
    @Test fun ownCellsIsUnchanged() = assertEquals(emptyMap<String, CellRect>(), Push.plan(page(b("a", 0, 0, S)), "a", CellRect(0, 0, 3, 2)))
    @Test fun sameSizeOntoNeighbourSwaps() = assertEquals(
        mapOf("a" to CellRect(3, 0, 3, 2), "b" to CellRect(0, 0, 3, 2)),
        Push.plan(page(b("a", 0, 0, S), b("b", 3, 0, S)), "a", CellRect(3, 0, 3, 2)))
    @Test fun partialOverlapPushesToNearest() = assertEquals(
        CellRect(5, 0, 3, 2), Push.plan(page(b("a", 0, 0, S), b("b", 3, 0, S)), "a", CellRect(2, 0, 3, 2))!!["b"])
    @Test fun biggerVictimDoesNotSwapIntoSmallHole() {
        val r = Push.plan(page(b("a", 0, 0, C1x1), b("m", 1, 0, M)), "a", CellRect(1, 0, 1, 1))!!
        assertEquals(CellRect(2, 0, 4, 3), r["m"])
    }
    @Test fun twoVictimsLargerFirst() {
        // M dragged from (0,0) to (6,0) covers s1 (6,0) and t (9,0). s1 first: nearest free (dist 3) is (3,0) by row.
        // t then: (10,0) is the nearest (dist 1).
        val p = page(b("a", 0, 0, M), b("s1", 6, 0, S), b("t", 9, 0, C1x1))
        val r = Push.plan(p, "a", CellRect(6, 0, 4, 3))!!
        assertEquals(
            mapOf("a" to CellRect(6, 0, 4, 3), "s1" to CellRect(3, 0, 3, 2), "t" to CellRect(10, 0, 1, 1)), r)
    }
    @Test fun placementOrderLargerFirst() = assertEquals(
        mapOf("a" to CellRect(3, 0, 3, 2), "s1" to CellRect(0, 0, 3, 2), "t" to CellRect(6, 0, 1, 1)),
        Push.plan(page(b("a", 9, 4, S), b("s1", 1, 0, S), b("t", 4, 0, C1x1)), "a", CellRect(3, 0, 3, 2)))
    @Test fun noRoomIsNull() = assertNull(Push.plan(fullPage(), "a", CellRect(1, 0, 3, 2)))
    @Test fun fullPageStillSwaps() = assertEquals(
        mapOf("a" to CellRect(3, 0, 3, 2), "b" to CellRect(0, 0, 3, 2)), Push.plan(fullPage(), "a", CellRect(3, 0, 3, 2)))
    @Test fun outOfBoundsOrWrongSizeOrUnknownIsNull() {
        val p = page(b("a", 0, 0, S))
        assertNull(Push.plan(p, "a", CellRect(10, 0, 3, 2)))
        assertNull(Push.plan(p, "a", CellRect(0, 0, 4, 3)))
        assertNull(Push.plan(p, "x", CellRect(0, 0, 3, 2)))
    }
    @Test fun hiddenTypeIsPushedLikeAny() = assertEquals(
        mapOf("a" to CellRect(3, 0, 3, 2), "b" to CellRect(0, 0, 3, 2)),
        Push.plan(page(b("a", 0, 0, S), b("b", 3, 0, S, BrickTypes.ENGINE)), "a", CellRect(3, 0, 3, 2)))
    @Test fun previewDropsDragged() = assertEquals(
        mapOf("b" to CellRect(0, 0, 3, 2)), Push.preview(page(b("a", 0, 0, S), b("b", 3, 0, S)), "a", CellRect(3, 0, 3, 2)))
    @Test fun previewEmptyWhenNoPlan() = assertEquals(emptyMap<String, CellRect>(), Push.preview(fullPage(), "a", CellRect(1, 0, 3, 2)))
    @Test fun movePushingAppliesAndKeepsOrder() {
        val l = lay(b("a", 0, 0, S), b("b", 3, 0, S))
        val n = EditOps.movePushing(l, 0, "a", 3, 0)!!
        assertEquals(listOf("a", "b"), n.pages[0].bricks.map { it.id })
        assertEquals(CellRect(3, 0, 3, 2), n.pages[0].bricks[0].rect)
        assertEquals(CellRect(0, 0, 3, 2), n.pages[0].bricks[1].rect)
        assertNull(EditOps.movePushing(l, 0, "a", 10, 0))
        assertEquals(l, EditOps.movePushing(l, 0, "a", 0, 0))
    }
    @Test fun randomLayoutsStayValid() {
        val rnd = Random(42)
        val sizes = BrickSize.entries
        repeat(500) { round ->
            var pg = BrickPage("p", emptyList())
            repeat(2 + rnd.nextInt(7)) { n ->
                val s = sizes[rnd.nextInt(sizes.size)]
                val start = Grid.firstFree(pg, s.w, s.h)
                val spot = CellRect(rnd.nextInt(Grid.COLS), rnd.nextInt(Grid.ROWS), s.w, s.h)
                val r = if (Grid.inBounds(spot) && Grid.canPlace(pg, spot)) spot else start
                if (r != null) pg = pg.copy(bricks = pg.bricks + BrickInstance("b$n", "battery", STANDARD_DESIGN, r))
            }
            val drag = pg.bricks[rnd.nextInt(pg.bricks.size)]
            val t = CellRect(rnd.nextInt(Grid.COLS - drag.rect.w + 1), rnd.nextInt(Grid.ROWS - drag.rect.h + 1), drag.rect.w, drag.rect.h)
            val plan = Push.plan(pg, drag.id, t) ?: return@repeat
            val msg = "round $round target $t"
            if (plan.isNotEmpty()) assertEquals(msg, t, plan[drag.id])
            val after = pg.bricks.map { br -> plan[br.id]?.let { br.copy(rect = it) } ?: br }
            after.forEach { assertTrue(msg, Grid.inBounds(it.rect)) }
            for (i in after.indices) for (j in i + 1 until after.size) assertTrue(msg, !Grid.overlaps(after[i].rect, after[j].rect))
            pg.bricks.zip(after).forEach { (o, n) ->
                assertEquals(msg, o.id, n.id)
                assertEquals(msg, o.rect.w, n.rect.w)
                assertEquals(msg, o.rect.h, n.rect.h)
                if (o.rect != n.rect) assertTrue(msg, o.id == drag.id || Grid.overlaps(o.rect, t))
            }
        }
    }
}
