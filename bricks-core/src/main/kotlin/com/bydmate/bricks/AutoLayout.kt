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
