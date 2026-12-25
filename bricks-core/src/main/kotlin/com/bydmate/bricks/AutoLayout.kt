@file:Suppress("MatchingDeclarationName") // the group brick's layout by size: plan, result and builder

package com.bydmate.bricks

data class SizePlan(val columns: Int, val smallRows: Int, val graph: Boolean, val graphLast: Boolean = false)

/** Ruling 7: the slots of a group brick by size (see [SizeProfile]); [hasGraph] picks the graph-present variant. */
fun sizePlan(size: BrickSize, hasGraph: Boolean): SizePlan =
    if (hasGraph) size.profile.planGraph else size.profile.planNoGraph

data class SizedLayout(
    val hero: String?,
    /** The second main metric, beside the first (null: one main metric at this size, or none chosen). */
    val hero2: String?,
    val graph: String?,
    val small: List<String>,
    val columns: Int,
    val smallRows: Int,
    val hidden: Int,
    val graphLast: Boolean = false,
)

/** Layout of a group brick by size: a hero, at L maybe one graph, and a few small tiles. */
@Suppress("LongParameterList") // the metrics, the two main ones, the size, the view lookup, the width cap
fun sizedLayout(
    enabled: List<String>,
    hero: String?,
    size: BrickSize,
    view: (String) -> String,
    maxColumns: Int = Int.MAX_VALUE,
    hero2: String? = null,
): SizedLayout {
    val heroKey = if (enabled.isEmpty()) null else if (hero != null && hero in enabled) hero else enabled.first()
    val hero2Key = hero2?.takeIf { size.profile.heroSlots >= 2 && it in enabled && it != heroKey }
    val rest = enabled.filter { it != heroKey && it != hero2Key }
    val graph = if (size.profile.graphSlot) rest.firstOrNull { isGraphView(view(it)) } else null
    val plan = sizePlan(size, graph != null)
    val columns = minOf(plan.columns, maxColumns).coerceAtLeast(1)
    val small = rest.filter { it != graph }.take(columns * plan.smallRows)
    return SizedLayout(heroKey, hero2Key, graph, small, columns, plan.smallRows, rest.size - (if (graph != null) 1 else 0) - small.size, plan.graphLast)
}
