@file:Suppress("MatchingDeclarationName") // AutoLayoutResult is the small result type of autoLayout

package com.bydmate.bricks

data class AutoLayoutResult(
    val hero: String?,
    val small: List<String>,
    val columns: Int,
    val heroRows: Int,
    val hidden: Int,
)

/** Auto-layout of a group brick: one hero metric plus small tiles that fit the w x h cell area. */
fun autoLayout(enabled: List<String>, hero: String?, w: Int, h: Int): AutoLayoutResult {
    val columns = maxOf(1, (w + 1) / 2)
    val heroKey = if (h >= 2 && enabled.isNotEmpty()) {
        if (hero != null && hero in enabled) hero else enabled.first()
    } else null
    val heroRows = when {
        heroKey == null -> 0
        h >= 4 -> 2
        else -> 1
    }
    val rest = if (heroKey == null) enabled else enabled.filter { it != heroKey }
    val capacity = columns * maxOf(0, h - heroRows)
    val small = rest.take(capacity)
    return AutoLayoutResult(heroKey, small, columns, heroRows, rest.size - small.size)
}

data class SizePlan(val columns: Int, val smallRows: Int, val graph: Boolean)

fun sizePlan(size: BrickSize, hasGraph: Boolean): SizePlan = when (size) {
    BrickSize.S -> SizePlan(2, 1, false)
    BrickSize.M -> SizePlan(2, 2, false)
    BrickSize.L -> if (hasGraph) SizePlan(3, 2, true) else SizePlan(3, 3, false)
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
