@file:Suppress("MatchingDeclarationName") // the group brick's layout by size: plan, result and builder

package com.bydmate.bricks

data class SizePlan(val columns: Int, val smallRows: Int, val graph: Boolean)

fun sizePlan(size: BrickSize, hasGraph: Boolean): SizePlan = when (size) {
    BrickSize.S -> SizePlan(2, 1, false)
    BrickSize.M -> SizePlan(2, 2, false)
    BrickSize.L -> if (hasGraph) SizePlan(3, 2, true) else SizePlan(3, 3, false)
    // Task 3 gives the new sizes their own plans; until then they take the S/M/L plan of the nearest shape.
    BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1 -> SizePlan(2, 1, false)
    BrickSize.C3x3 -> SizePlan(2, 1, false)
    BrickSize.C3x4, BrickSize.C4x4 -> SizePlan(2, 2, false)
}

data class SizedLayout(
    val hero: String?,
    val graph: String?,
    val small: List<String>,
    val columns: Int,
    val smallRows: Int,
    val hidden: Int,
)

/** Layout of a group brick by size: a hero, at L maybe one graph, and a few small tiles. */
fun sizedLayout(
    enabled: List<String>,
    hero: String?,
    size: BrickSize,
    view: (String) -> String,
    maxColumns: Int = Int.MAX_VALUE,
): SizedLayout {
    val heroKey = if (enabled.isEmpty()) null else if (hero != null && hero in enabled) hero else enabled.first()
    val rest = enabled.filter { it != heroKey }
    val graph = if (size == BrickSize.L) rest.firstOrNull { isGraphView(view(it)) } else null
    val plan = sizePlan(size, graph != null)
    val columns = minOf(plan.columns, maxColumns).coerceAtLeast(1)
    val small = rest.filter { it != graph }.take(columns * plan.smallRows)
    return SizedLayout(heroKey, graph, small, columns, plan.smallRows, rest.size - (if (graph != null) 1 else 0) - small.size)
}
