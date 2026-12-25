package com.bydmate.bricks

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * How every tile with its own layout lays out at every size it takes — one row per size, one column per tile.
 * A new size is a row here; a new tile with its own layout is a column. A size a tile does not take shows «·».
 * Columns: clock (date sun second), weather, buttons, messages, navigator (street eta), schema body, schema tyres,
 * period, health, player (layout + artist progress source stacked).
 */
class SizeLayoutGoldenTest {

    private companion object {
        /** A size none of these tiles takes (the suspension's 1×2, the pages). */
        const val NONE = "· · · · · · · · · ·"
    }

    private fun b(v: Boolean) = if (v) "t" else "f"
    private fun panel(p: PanelShow?) = p?.let { "${it.cells}${b(it.week)}${it.lines}" } ?: "-"
    private fun schema(s: SchemaShow) = "${s.part.name.take(3)}${b(s.more)}"

    private fun col(type: String, size: BrickSize, f: (BrickSize) -> String) =
        if (size in BrickTypes.byId(type)!!.sizes) f(size) else "·"

    private fun row(size: BrickSize): String = listOf(
        col(BrickTypes.CLOCK, size) { clockShow(it).run { b(date) + b(sun) + b(secondHand) } },
        col(BrickTypes.WEATHER, size) { wxArrangement(it).name },
        col(BrickTypes.BUTTONS, size) { Buttons.grid(it).let { g -> "${g.first}x${g.second}" } },
        col(BrickTypes.MESSAGES, size) { messagesLines(it).toString() },
        col(BrickTypes.NAVIGATOR, size) { navShow(it).run { b(street) + b(eta) } },
        col(BrickTypes.BODY, size) { schema(schemaShow("body", it)) },
        col(BrickTypes.TYRES, size) { schema(schemaShow("tyres", it)) },
        col(BrickTypes.PERIOD, size) { panel(periodShow(it)) },
        col(BrickTypes.HEALTH, size) { panel(healthShow(it)) },
        col(BrickTypes.PLAYER, size) {
            playerLayout(it).name + ":" + playerParts(it).run { b(artist) + b(progress) + b(source) + b(stacked) }
        },
    ).joinToString(" ")

    private val expected: Map<BrickSize, String> = mapOf(
        BrickSize.C1x1 to "fff TINY 1x1 0 ff GROf GROf - - ·",
        BrickSize.C2x1 to "tff ROW 2x1 1 ff GROf GROf - - MINI:tftf",
        BrickSize.C3x1 to "tff ROW 3x1 1 tf GROf GROf - - MINI:tftf",
        BrickSize.C5x1 to "tff ROW 5x1 1 tf GROf GROf - - FULL:tftf",
        BrickSize.S to "ttt COMPACT 2x1 2 ff SUMf SCHf 3f0 2f0 COMPACT:tftf",
        BrickSize.C4x2 to "ttt MAIN_PANEL 3x1 2 tf SUMf SCHf 4f0 3f0 COMPACT:tftf",
        BrickSize.C3x3 to "ttt TALL 2x2 3 tf SCHf SCHt 2t0 3f0 FULL:tfft",
        BrickSize.M to "ttt FULL 3x2 3 tf SCHf SCHt 3t0 4f0 FULL:tttf",
        BrickSize.C3x4 to "ttt TALL_HOURS 2x3 4 tt SCHf SCHt 2t3 3f3 FULL:tttt",
        BrickSize.C4x4 to "ttt FULL 3x3 4 tt SCHt SCHt 3t3 4f3 FULL:tttf",
        BrickSize.L to "ttt FULL 4x3 4 tt SCHt SCHt 4t5 4f5 FULL:tttf",
        BrickSize.C1x2 to NONE,
        BrickSize.C12x6 to NONE,
        BrickSize.C4x6 to NONE,
        BrickSize.C5x6 to NONE,
        BrickSize.C6x6 to NONE,
        BrickSize.C7x6 to NONE,
        BrickSize.C8x6 to NONE,
    )

    @Test fun layoutsAreUnchanged() {
        val all = { m: (BrickSize) -> String? -> BrickSize.entries.joinToString("\n") { "${it.name}: ${m(it)}" } }
        assertEquals(all { expected[it] }, all(::row))
    }
}
